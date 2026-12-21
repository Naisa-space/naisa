// 테스트 프로필 backend와 실제 FE로 15단계 이사 견적 요청 흐름을 검증한다.
// 프로젝트 진입 → 견적 임시 저장 → 이어쓰기 → 첨부 확인 → 게시 → 원본 수정 후 스냅샷 유지 → 내 요청 조회 → 취소 → 재요청
// 주소 검색 창(카카오 우편번호)은 외부 팝업이라 자동화하지 않고, 스크립트를 막아 직접 입력 경로를 확인한다.
// 사용법: node tools/e2e/quote.mjs <화면 주소> <backend 주소> [스크린샷 폴더]
import { chromium } from 'playwright'

import { pickDate, pickOption } from './support/quote-session.mjs'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', shots] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })

function expect(condition, message) {
  if (!condition) throw new Error(message)
}

const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const login = await context.request.get(`${backend}/test/login/1`)
if (!login.ok()) throw new Error(`테스트 로그인 실패: ${login.status()}`)
await context.route('**/postcode.v2.js', (route) => route.abort())
const page = await context.newPage()
const button = (name) => page.getByRole('button', { name, exact: true })
const shot = async (name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const log = (step) => console.log(`✓ ${step}`)
const kstDate = (days) => new Date(Date.now() + 9 * 3600_000 + days * 86_400_000).toISOString().slice(0, 10)

async function fillLocation(legend, postal, address, region) {
  await page.getByRole('group', { name: legend }).getByRole('button', { name: '주소 검색' }).click()
  await page.getByText('주소 검색을 불러오지 못했어요.', { exact: false }).first().waitFor()
  await page.getByLabel(`${legend} 우편번호`).fill(postal)
  await page.getByLabel(`${legend} 주소`, { exact: true }).fill(address)
  await pickOption(page.getByLabel(`${legend} 지역`), region)
}

try {
  // 프로젝트와 이삿짐 준비
  await page.goto(`${url}/work-spaces`)
  await button('새 워크스페이스').first().click()
  await page.getByLabel('워크스페이스 이름').fill('견적 E2E 집')
  await button('만들고 이동하기').click()
  await page.waitForURL(/\/work-spaces\/\d+(?:\?|$)/)
  const projectId = page.url().match(/work-spaces\/(\d+)/)[1]
  await button('예시 평면도로 시작하기').click()
  await page.getByText('서버에 저장됨').waitFor()
  await page.goto(`${url}/work-spaces/${projectId}/moving-items`)
  await button('보유 가구 가져오기').click()
  await page.getByText('보유 가구 6개를 이삿짐 목록에 추가했어요.').waitFor()

  // 워크스페이스 메뉴 → 이사 견적 → 작성 시작
  await page.goto(`${url}/work-spaces/${projectId}`)
  await page.getByRole('link', { name: '이사 견적' }).click()
  await page.waitForURL(/\/quotes$/)
  await button('견적 요청 작성하기').click()
  await page.waitForURL(/\/quotes\/\d+\/edit/)
  const requestId = page.url().match(/quotes\/(\d+)/)[1]
  log('프로젝트 진입 → 견적 요청 시작')

  // 주소(직접 입력 대체 경로) → 임시 저장 → 새로고침 후 이어쓰기
  await fillLocation('출발지', '06236', '서울 강남구 테헤란로 152', '서울특별시')
  await page.getByLabel('출발지 상세 주소').fill('1201호')
  await fillLocation('도착지', '13529', '경기 성남시 분당구 판교역로 166', '경기도')
  await button('임시 저장').click()
  await page.getByText('마지막 저장', { exact: false }).waitFor()
  await page.goto(`${url}/work-spaces/${projectId}/quotes`)
  await page.getByText('작성 중인 견적 요청이 있어요').waitFor()
  await button('이어서 작성하기').click()
  await page.waitForURL(/\/edit/)
  expect((await page.getByLabel('출발지 상세 주소').inputValue()) === '1201호', '이어쓰기에서 저장 값 유지')
  log('임시 저장 → 이어서 작성')

  // 일정 → 작업 환경 → 이사 유형
  await button('저장하고 다음').click()
  await pickDate(page.getByLabel('이사 예정일'), kstDate(10))
  await page.getByLabel('오전 (8~12시)').check()
  await button('저장하고 다음').click()
  await page.getByLabel('출발지 층수').fill('12')
  await page.getByRole('group', { name: '출발지 엘리베이터' }).getByLabel('사용 가능').check()
  await page.getByRole('group', { name: '출발지 주차' }).getByLabel('주차 가능').check()
  await page.getByLabel('도착지 층수').fill('-1')
  await page.getByRole('group', { name: '도착지 엘리베이터' }).getByLabel('없음·사용 불가').check()
  await page.getByRole('group', { name: '도착지 주차' }).getByLabel('제한적(협의 필요)').check()
  await button('저장하고 다음').click()
  await page.getByLabel('가정 이사').check()
  await page.getByLabel('포장 이사', { exact: true }).check()
  await page.getByLabel('요청 사항 (선택)').fill('피아노 있음')
  await button('저장하고 다음').click()

  // 첨부 확인
  await page.getByTestId('attach-inventory-summary').waitFor()
  const attached = await page.getByTestId('attach-inventory-summary').innerText()
  expect(attached.includes('이사 대상 6개'), `이삿짐 첨부 미리보기: ${attached}`)
  await page.getByTestId('attach-layout-summary').waitFor()
  await page.getByTestId('target-count').waitFor()
  await shot('01-attachments')
  log('이삿짐·배치도 첨부 확인')

  // 최종 확인 → 게시
  await button('저장하고 다음').click()
  expect((await page.getByTestId('review-missing').count()) === 0, '빠진 항목 없음')
  await button('견적 요청 게시하기').click()
  await page.getByRole('dialog', { name: '견적 요청 게시' }).getByRole('button', { name: '게시하기' }).click()
  await page.waitForURL(new RegExp(`/quotes/${requestId}$`))
  await page.getByTestId('quote-status').filter({ hasText: '견적 모집 중' }).waitFor()
  const frozen = await page.getByTestId('detail-inventory-summary').innerText()
  await shot('02-published')
  log('게시 → 견적 모집 중')

  // 원본 이삿짐을 고쳐도 게시된 고정본은 그대로
  await page.goto(`${url}/work-spaces/${projectId}/moving-items`)
  await page.getByRole('switch').first().click()
  await page.getByRole('switch', { checked: false }).first().waitFor()
  await page.goto(`${url}/work-spaces/${projectId}/quotes/${requestId}`)
  await page.getByTestId('detail-inventory-summary').waitFor()
  expect((await page.getByTestId('detail-inventory-summary').innerText()) === frozen, '원본 수정 후에도 고정본 유지')
  log('원본 수정 후 스냅샷 유지')

  // 내 요청 목록 → 취소 → 재요청
  await page.goto(`${url}/work-spaces/${projectId}/quotes`)
  await page.getByRole('link', { name: `요청 #${requestId}` }).click()
  await button('요청 취소').click()
  const dialog = page.getByRole('dialog', { name: '견적 요청 취소' })
  await dialog.getByLabel('취소 사유 (선택)').fill('이사 날짜 변경')
  await dialog.getByRole('button', { name: '취소하기' }).click()
  await page.getByTestId('quote-status').filter({ hasText: '취소됨' }).waitFor()
  log('취소')
  await button('같은 조건으로 다시 요청').click()
  await page.waitForURL(/\/quotes\/\d+\/edit/)
  const nextId = page.url().match(/quotes\/(\d+)/)[1]
  expect(nextId !== requestId, '새 요청이 만들어진다')
  expect((await page.getByLabel('출발지 상세 주소').inputValue()) === '1201호', '조건이 복사된다')
  await page.goto(`${url}/work-spaces/${projectId}/quotes`)
  await page.getByText(`#${requestId} 재요청`).waitFor()
  await shot('03-list')
  log('재요청 → 조건 복사·이전 요청 기록 유지')
  console.log(JSON.stringify({ ok: true, projectId, requestId, nextId }))
} catch (error) {
  await page.screenshot({ path: `${shots ?? '.'}/quote-failure.png`, fullPage: true }).catch(() => undefined)
  throw error
} finally {
  await browser.close()
}
