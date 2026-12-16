// 테스트 프로필 backend와 실제 FE를 연결해 MVP의 두 핵심 사용자 흐름을 검증한다.
// 사용법: node tools/e2e/mvp.mjs <화면 주소> <backend 주소>
import { chromium } from 'playwright'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080'] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })

async function login(userId) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const response = await context.request.get(`${backend}/test/login/${userId}`)
  if (!response.ok()) throw new Error(`테스트 로그인 실패: ${response.status()}`)
  return context
}

const owner = await login(1)
const page = await owner.newPage()
const button = (name) => page.getByRole('button', { name, exact: true })

try {
  // 카카오 대신 같은 JWT/Refresh Token 계약을 쓰는 테스트 로그인으로 시작한다.
  await page.goto(`${url}/work-spaces`)
  await button('새 워크스페이스').first().click()
  await page.getByLabel('워크스페이스 이름').fill('MVP 통합 테스트 집')
  await button('만들고 이동하기').click()
  await page.waitForURL(/\/work-spaces\/\d+(?:\?|$)/)
  const workspaceUrl = page.url()

  await button('예시 평면도로 시작하기').click()
  await page.getByText('서버에 저장됨').waitFor()

  // 저장된 현재 배치를 고정 버전으로 남긴다.
  await button('버전 기록').click()
  await page.getByLabel('버전 이름').fill('외부 공유 기준')
  await button('저장').click()
  await page.getByRole('button', { name: /^외부 공유 기준/ }).waitFor()

  // 소유자가 공유 링크를 발급하고 비회원 모바일 화면에서 3D와 현장 가이드를 연다.
  await button('공유').click()
  await page.getByRole('dialog', { name: '배치도 공유' }).waitFor()
  await button('조회 링크 발급').click()
  const shareUrl = await page.getByLabel('이번에 발급한 링크').inputValue()
  const publicContext = await browser.newContext({ viewport: { width: 390, height: 844 } })
  const publicPage = await publicContext.newPage()
  await publicPage.goto(shareUrl)
  await publicPage.getByRole('heading', { name: '공유 배치도' }).waitFor()
  await publicPage.getByRole('heading', { name: '방별 가구 위치' }).waitFor()
  await publicPage.getByText('3D 배치도', { exact: false }).first().waitFor()
  await publicContext.close()
  await page.getByRole('dialog', { name: '배치도 공유' })
    .getByRole('button', { name: '닫기' }).last().click()

  // 간단 MIBT 10문항을 완료하고 결과가 저장·조회되는지 확인한다.
  await page.goto(`${url}/mibt/test/quick`)
  for (let index = 0; index < 10; index += 1) {
    await page.getByRole('radio').first().check()
    if (index < 9) await button('다음').click()
    else await button('결과 보기').click()
  }
  await page.waitForURL(/\/mibt\/results\/\d+$/)
  await page.getByText('추천 스타일', { exact: true }).waitFor()

  // 완료한 MIBT와 현재 워크스페이스를 가진 사용자로 남이사 질문·SSE·재조회를 확인한다.
  await page.goto(workspaceUrl)
  await page.getByText('서버에 저장됨').waitFor()
  await button('남이사 챗봇').click()
  await page.getByLabel('남이사에게 질문').fill('내 MIBT 취향에 맞게 거실 배치를 추천해 줘')
  await button('질문 보내기').click()
  const answer = '최근 MIBT 취향과 현재 배치를 함께 확인했어요. 동선을 비우고 가구 간격을 먼저 맞춰 보세요.'
  await page.getByText(answer, { exact: true }).waitFor()
  await page.reload()
  await page.getByText('서버에 저장됨').waitFor()
  await button('남이사 챗봇').click()
  await page.getByText(answer, { exact: true }).waitFor()

  console.log(JSON.stringify({
    projectWorkspaceShare: 'passed',
    anonymousMobileGuide: 'passed',
    mibtChatHistory: 'passed',
    workspaceUrl,
  }, null, 2))
} finally {
  await browser.close()
}
