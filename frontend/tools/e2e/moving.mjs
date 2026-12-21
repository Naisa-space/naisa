// 테스트 프로필 backend와 실제 FE를 연결해 12단계 이삿짐 목록 흐름을 검증한다.
// 프로젝트 진입 → 보유 가구 가져오기 → 일부 제외 → 박스 추가 → 치수 수정 → 방별 필터 → 예상 부피 → 새로고침
// 사용법: node tools/e2e/moving.mjs <화면 주소> <backend 주소> [스크린샷 폴더]
import { chromium } from 'playwright'

import { pickOption } from './support/quote-session.mjs'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', shots] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })

async function login(userId) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const response = await context.request.get(`${backend}/test/login/${userId}`)
  if (!response.ok()) throw new Error(`테스트 로그인 실패: ${response.status()}`)
  return context
}

function expect(condition, message) {
  if (!condition) throw new Error(message)
}

const owner = await login(1)
const page = await owner.newPage()
const button = (name) => page.getByRole('button', { name, exact: true })
const shot = async (name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const totalVolume = () => page.getByTestId('total-volume').innerText()

try {
  // 예시 평면도: 보유 가구 6개(거실 4·침실 2), 구매 예정 2개, 처분 1개
  await page.goto(`${url}/work-spaces`)
  await button('새 워크스페이스').first().click()
  await page.getByLabel('워크스페이스 이름').fill('이삿짐 E2E 집')
  await button('만들고 이동하기').click()
  await page.waitForURL(/\/work-spaces\/\d+(?:\?|$)/)
  await button('예시 평면도로 시작하기').click()
  await page.getByText('서버에 저장됨').waitFor()

  // 워크스페이스 메뉴에서 이삿짐 목록으로 이동한다.
  await page.getByRole('link', { name: '이삿짐 목록' }).click()
  await page.waitForURL(/\/work-spaces\/\d+\/moving-items/)
  await page.getByText('아직 이삿짐이 없어요').waitFor()
  await shot('01-empty')

  await button('보유 가구 가져오기').click()
  await page.getByText('보유 가구 6개를 이삿짐 목록에 추가했어요.').waitFor()
  expect((await page.getByRole('switch').count()) === 6, '보유 가구 6개만 가져와야 한다')
  const afterImport = await totalVolume()

  // 다시 가져와도 중복되지 않는다.
  await button('보유 가구 가져오기').click()
  await page.getByText('새로 가져올 보유 가구가 없어요', { exact: false }).waitFor()
  expect((await page.getByRole('switch').count()) === 6, '재가져오기 후에도 6개여야 한다')

  // 첫 품목을 이사 대상에서 제외하면 합계가 줄어든다.
  const firstSwitch = page.getByRole('switch').first()
  await firstSwitch.click()
  await page.getByRole('switch', { checked: false }).first().waitFor()
  const afterExclude = await totalVolume()
  expect(afterExclude !== afterImport, `제외 후 합계가 바뀌어야 한다: ${afterImport} → ${afterExclude}`)

  // 치수 없이 박스를 추가하면 미산정으로 남는다.
  await button('박스·기타 추가').click()
  const form = page.getByRole('dialog', { name: '박스·기타 짐 추가' })
  await form.getByLabel('이름').fill('책 박스')
  await pickOption(form.getByLabel('방'), '침실')
  await form.getByLabel('수량').fill('3')
  await form.getByRole('button', { name: '추가하기' }).click()
  await page.getByRole('button', { name: '책 박스 미산정, 치수 입력' }).waitFor()
  expect((await totalVolume()) === afterExclude, '미산정 박스는 합계에 더하지 않는다')
  await page.getByText('미산정 품목 1개는 합계에서 빠져 있어요', { exact: false }).waitFor()

  // 미산정 버튼으로 치수를 입력한다: 400 × 300 × 250 × 3 = 0.09 m³
  await page.getByRole('button', { name: '책 박스 미산정, 치수 입력' }).click()
  const edit = page.getByRole('dialog', { name: '이삿짐 수정' })
  expect(await edit.getByLabel('가로').evaluate((input) => input === document.activeElement), '가로 칸에 포커스')
  await edit.getByLabel('가로').fill('400')
  await edit.getByLabel('깊이').fill('300')
  await edit.getByLabel('높이').fill('250')
  await edit.getByRole('button', { name: '저장하기' }).click()
  await page.getByText('0.09 m³', { exact: true }).waitFor()
  const afterBox = await totalVolume()
  expect(afterBox !== afterExclude, '치수를 넣으면 합계에 더해진다')
  await shot('02-list')

  // 방별 필터: 침실 + 박스. 요약은 전체 기준과 선택 범위 기준을 따로 표시한다.
  await page.getByRole('group', { name: '이삿짐 필터' }).getByLabel('방').click()
  await page.getByRole('option', { name: '침실 (3)', exact: true }).click()
  await page.getByText('선택 범위 기준').waitFor()
  await page.getByRole('group', { name: '종류' }).getByRole('button', { name: '박스', exact: true }).click()
  await page.waitForURL(/room=.*&kind=BOX|kind=BOX.*room=/)
  expect((await page.getByTestId('scope-volume').innerText()) === '0.09 m³', '침실·박스 범위는 0.09 m³')
  expect((await totalVolume()) === afterBox, '필터를 바꿔도 전체 기준 합계는 그대로다')
  await page.getByLabel('선택 범위 기준 예상 부피').getByText('침실 · 박스 예상 부피').waitFor()
  const roomOptions = await page.getByRole('group', { name: '이삿짐 필터' }).getByLabel('방').innerText()
  expect(roomOptions.includes('미분류'), '방 필터에서 미분류를 고를 수 있다')
  await shot('03-filtered')

  // 새로고침해도 서버 상태(제외·박스·치수)와 필터가 유지된다.
  await page.reload()
  await page.getByText('선택 범위 기준').waitFor()
  expect((await totalVolume()) === afterBox, '새로고침 후 합계 유지')
  expect((await page.getByTestId('scope-volume').innerText()) === '0.09 m³', '새로고침 후 필터 범위 유지')
  await button('필터 초기화').first().click()
  await page.getByRole('switch', { checked: false }).first().waitFor()
  expect((await page.getByRole('switch').count()) === 7, '보유 가구 6개 + 박스 1개')

  // 삭제 확인 후 목록과 합계가 갱신된다.
  await page.getByRole('button', { name: '책 박스 삭제' }).click()
  await page.getByRole('dialog', { name: '이삿짐 삭제' }).getByRole('button', { name: '삭제하기' }).click()
  await page.getByText('‘책 박스’을(를) 목록에서 삭제했어요.').waitFor()
  expect((await totalVolume()) === afterExclude, '삭제 후 합계가 박스 추가 전으로 돌아온다')

  console.log(JSON.stringify({ ok: true, afterImport, afterExclude, afterBox, url: page.url() }))
} catch (error) {
  await page.screenshot({ path: `${shots ?? '.'}/moving-failure.png`, fullPage: true }).catch(() => undefined)
  throw error
} finally {
  await browser.close()
}
