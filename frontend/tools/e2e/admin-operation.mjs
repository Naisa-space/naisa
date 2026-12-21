// 테스트 프로필 backend와 실제 FE로 21단계 관리자 운영 흐름을 검증한다.
// 관리자 로그인 → 견적·매칭 현황 → 신고 상세 확인 및 처리 → 리뷰 숨김 → 공개 화면·평점 확인 → 운영 통계
// 그리고 일반 회원·업체 차단, 중복 처리, 처리 중 중복 실행, 빈 목록·조회 실패·권한 오류, 기간 경계
// 사용법: node tools/e2e/admin-operation.mjs <화면 주소> <backend 주소> <관리자 회원 ID> [스크린샷 폴더]
import { randomUUID } from 'node:crypto'

import { chromium } from 'playwright'

import { dateText, expect, kstDate, log, openSession, pickDate, publishRequest, submitOffer } from './support/quote-session.mjs'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', adminId = '3', shots] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })
const owner = await openSession(browser, backend, 1)
const member = await openSession(browser, backend, 2)
const partner = await openSession(browser, backend, 11)
const admin = await openSession(browser, backend, adminId)
const { page } = admin
const shot = async (name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const today = kstDate(0)
const period = `from=${today}&to=${today}`
const total = async () => Number((await page.getByTestId('total').innerText()).match(/\d+/)[0])
const stats = async (range = period) => (await admin.call('GET', `/admin/operation-stats?${range}`)).data
const yesterday = `from=${kstDate(-1)}&to=${kstDate(-1)}`

/** 요청 → 견적 → 선택 → 수락까지 마친 매칭 */
async function confirmMatch() {
  const { projectId, requestId } = await publishRequest(owner, url)
  const offerId = await submitOffer(partner, url, requestId, { base: 1000000, detail: 100000, conditional: 120000 })
  const { data } = await owner.call('POST', `/projects/${projectId}/quote-requests/${requestId}/matches`,
    { selectKey: randomUUID(), offerId, offerRevision: 1, contactName: '테스트 고객', contactPhone: '010-0000-0000' })
  await partner.call('POST', `/partner/matches/${data.id}/accept`, {})
  return { projectId, requestId, offerId, matchId: data.id, companyId: data.company.id }
}

try {
  // 앞선 실행이 남긴 처리 전 신고는 같은 대상의 새 신고를 막으므로 먼저 정리한다.
  for (const { id } of (await admin.call('GET', '/admin/reports?status=RECEIVED&size=100')).data.content) {
    await admin.call('POST', `/admin/reports/${id}/handle`, { result: 'DISMISSED', reason: 'E2E 준비' })
  }
  const before = await stats()
  const beforeYesterday = await stats(yesterday)
  const { projectId, requestId, offerId, matchId, companyId } = await confirmMatch()
  const profileRating = async () => {
    await member.page.goto(`${url}/partners/${companyId}`)
    const summary = member.page.getByTestId('rating-summary').first()
    await summary.waitFor()
    return summary.innerText()
  }
  const ratingBefore = await profileRating()
  await partner.call('POST', `/partner/matches/${matchId}/start`, {})
  await partner.call('POST', `/partner/matches/${matchId}/complete`, {})
  const reviewApi = `/projects/${projectId}/matches/${matchId}/review`
  const reviewId = (await owner.call('POST', reviewApi, { rating: 1, content: '욕설이 담긴 리뷰' })).data.id
  expect((await profileRating()) !== ratingBefore, '숨기기 전에는 평점에 들어간다')
  const report = async (session, body) => (await session.call('POST', '/reports', body))
  const reviewReport = (await report(partner, { targetType: 'REVIEW', targetId: reviewId, reason: 'ABUSE', detail: '욕설이 있어요' }))
  expect(reviewReport.status === 200, `리뷰 신고: ${reviewReport.status} ${reviewReport.code}`)
  const companyReport = await report(member, { targetType: 'COMPANY', targetId: companyId, reason: 'FALSE_INFORMATION' })
  const memberReport = await report(partner, { targetType: 'MEMBER', matchId, reason: 'NO_SHOW' })
  expect(companyReport.status === 200 && memberReport.status === 200, '업체·회원 신고')
  expect((await report(member, { targetType: 'COMPANY', targetId: companyId, reason: 'SPAM' })).status === 409, '처리 전 중복 신고')
  log('준비: 요청 → 견적 → 매칭 완료 → 리뷰 → 신고 세 건(신고 화면이 없어 API로 접수)')

  // 일반 회원과 업체는 화면과 API 모두 막힌다.
  for (const session of [member, partner]) {
    for (const path of ['quotes', 'matches', 'reports', 'stats']) {
      await session.page.goto(`${url}/admin/${path}`)
      await session.page.waitForURL((current) => current.pathname === '/')
    }
    for (const path of ['quote-requests', 'quote-offers', `matches/${matchId}`, 'reports', 'operation-stats']) {
      expect((await session.call('GET', `/admin/${path}`)).status === 403, `관리자 API 차단 ${path}`)
    }
    expect((await session.call('POST', `/admin/reviews/${reviewId}/hide`, { reason: '침입' })).status === 403, '숨김 차단')
  }
  log('일반 회원·업체의 관리자 화면 → 홈, 관리자 API → 403')

  // 견적 현황: 검색·상태·기간 → 상세
  await page.goto(`${url}/admin`)
  await page.getByRole('link', { name: '견적 현황' }).click()
  await page.getByTestId(`request-${requestId}`).getByText('업체 확정').waitFor()
  await page.getByRole('button', { name: '모집 마감', exact: true }).click()
  await page.waitForURL(/status=CLOSED/)
  await page.getByTestId(`request-${requestId}`).waitFor({ state: 'detached' })
  await page.getByRole('group', { name: '상태' }).getByRole('button', { name: '전체', exact: true }).click()
  await page.getByLabel('업체명·번호').fill(String(requestId))
  await pickDate(page.getByLabel('시작일'), today)
  await pickDate(page.getByLabel('종료일'), kstDate(-1))
  await admin.button('조회').click()
  await page.getByText('시작일이 종료일보다 늦어요.').waitFor()
  await pickDate(page.getByLabel('종료일'), today)
  await admin.button('조회').click()
  await page.waitForURL(new RegExp(`q=${requestId}`))
  await page.getByTestId(`request-${requestId}`).waitFor()
  await page.reload()
  await page.getByTestId(`request-${requestId}`).waitFor()
  expect((await page.getByLabel('시작일').innerText()).includes(dateText(today)), '새로고침 뒤 조건 유지')
  await shot('21-01-quotes')
  await page.getByRole('link', { name: `요청 #${requestId}` }).click()
  await page.getByTestId(`offer-${offerId}`).getByText('매칭됨').waitFor()
  const detailText = await page.locator('main').innerText()
  expect(!/비밀로|테스트 고객|010-0000|피아노/.test(detailText), '요청 상세에 주소·연락처·요청 사항이 없다')
  await shot('21-02-quote')
  await page.goto(`${url}/admin/quotes?view=offers&q=${encodeURIComponent('가온')}`)
  await page.getByTestId(`offer-${offerId}`).getByText('1,100,000원').waitFor()
  await page.goto(`${url}/admin/quotes?q=${encodeURIComponent('없는업체이름')}`)
  await page.getByText('조건에 맞는 견적 요청이 없어요.').waitFor()
  log('견적 현황: 상태·검색·기간, 새로고침 유지, 목록 → 상세, 제출 현황, 빈 목록')

  // 매칭 현황
  await page.getByRole('link', { name: '매칭 현황' }).click()
  await page.getByRole('button', { name: '완료', exact: true }).click()
  await page.getByTestId(`match-${matchId}`).getByText('이사 완료').waitFor()
  await page.getByRole('button', { name: '수락 대기', exact: true }).click()
  await page.getByTestId(`match-${matchId}`).waitFor({ state: 'detached' })
  await page.getByRole('button', { name: '완료', exact: true }).click()
  await page.getByTestId(`match-${matchId}`).waitFor()
  await shot('21-03-matches')
  await page.getByRole('link', { name: `매칭 #${matchId}` }).click()
  await page.getByTestId('match-history').getByText('매칭 수락').waitFor()
  expect(!/비밀로|테스트 고객|010-0000/.test(await page.locator('main').innerText()), '매칭 상세에 고객 정보가 없다')
  await shot('21-04-match')
  log('매칭 현황: 상태별 조회, 상세와 이력')

  // 조회 실패와 권한 오류
  await page.route('**/api/admin/reports?*', (route) => route.abort())
  await page.getByRole('link', { name: '신고 관리' }).click()
  await admin.button('다시 시도').waitFor()
  await page.unroute('**/api/admin/reports?*')
  await admin.button('다시 시도').click()
  await page.getByTestId(`report-${reviewReport.data.id}`).waitFor()
  await page.route('**/api/admin/matches?*', (route) => route.fulfill({ status: 403, contentType: 'application/json',
    body: JSON.stringify({ success: false, error: { code: 'AUTH_ADMIN_403', message: '' } }) }))
  await page.getByRole('link', { name: '매칭 현황' }).click()
  await page.getByTestId('admin-forbidden').waitFor()
  await page.unroute('**/api/admin/matches?*')
  await page.goto(`${url}/admin/reports/99999999`)
  await page.getByText('신고 정보를 찾을 수 없어요.').waitFor()
  log('조회 실패 → 다시 시도, 권한 오류(응답 대역)·없는 신고 안내')

  // 신고 상세 → 리뷰 숨김 → 처리
  await page.goto(`${url}/admin/reports?status=RECEIVED&targetType=REVIEW`)
  await shot('21-05-reports')
  await page.getByRole('link', { name: `신고 #${reviewReport.data.id}` }).click()
  await page.getByTestId('reported-content').filter({ hasText: '욕설이 담긴 리뷰' }).waitFor()
  await admin.button('리뷰 숨기기').click()
  const hideDialog = page.getByRole('dialog', { name: '리뷰 숨김' })
  await hideDialog.getByRole('button', { name: '숨기기', exact: true }).click()
  await hideDialog.getByText('사유를 1~500자로 입력해 주세요.').waitFor()
  await hideDialog.getByLabel('숨김 사유').fill('욕설로 운영 정책 위반')
  await shot('21-06-hide')
  // 응답을 붙잡아 두고 두 번 눌러도 한 번만 보내고, 신고 처리도 막히는지 본다.
  let release
  const held = new Promise((resolve) => { release = resolve })
  let hideRequests = 0
  await page.route('**/api/admin/reviews/*/hide', async (route) => {
    hideRequests++
    await held
    await route.continue()
  })
  await hideDialog.getByRole('button', { name: '숨기기', exact: true }).dblclick()
  await hideDialog.getByRole('button', { name: '숨기는 중' }).waitFor()
  expect(await page.locator('button', { hasText: '신고 처리하기' }).isDisabled(), '숨기는 동안 신고 처리 잠금')
  release()
  await page.getByTestId('review-visibility').filter({ hasText: '숨김' }).waitFor()
  expect(hideRequests === 1, `숨김 요청 ${hideRequests}번`)
  await page.unroute('**/api/admin/reviews/*/hide')

  // 다른 탭이 같은 신고를 열어 두었다가 다른 결과로 처리하려 한다.
  const tab = await admin.context.newPage()
  await tab.goto(page.url())
  await tab.getByRole('button', { name: '신고 처리하기' }).click()
  await admin.button('신고 처리하기').click()
  const handleDialog = page.getByRole('dialog', { name: '신고 처리' })
  await handleDialog.getByLabel('처리 사유').fill('리뷰를 숨겼습니다')
  await handleDialog.getByRole('button', { name: '처리하기', exact: true }).dblclick()
  await page.getByTestId('report-status').filter({ hasText: '조치함' }).waitFor()
  await page.getByTestId('report-history').getByText('리뷰를 숨겼습니다').waitFor()
  await shot('21-07-handled')
  const other = tab.getByRole('dialog', { name: '신고 처리' })
  await other.getByRole('radio', { name: /기각/ }).check()
  await other.getByLabel('처리 사유').fill('다른 결과')
  await other.getByRole('button', { name: '처리하기', exact: true }).click()
  await tab.getByTestId('report-notice').filter({ hasText: '먼저' }).waitFor()
  await tab.getByTestId('report-status').filter({ hasText: '조치함' }).waitFor()
  await tab.close()
  const handle = (result) => admin.call('POST', `/admin/reports/${reviewReport.data.id}/handle`, { result, reason: '반복' })
  const repeated = await handle('RESOLVED')
  expect(repeated.status === 200 && repeated.data.handleReason === '리뷰를 숨겼습니다', '같은 결과 반복은 처음 결과')
  expect((await handle('DISMISSED')).status === 409, '다른 결과는 409')
  const logs = async (type, id) => (await admin.call('GET', `/admin/audit-logs?targetType=${type}&targetId=${id}`)).data.content
  expect((await logs('REPORT', reviewReport.data.id)).length === 1, '처리 이력은 하나')
  await admin.call('POST', `/admin/reviews/${reviewId}/hide`, { reason: '다른 사유' })
  const hideLogs = await logs('REVIEW', reviewId)
  expect(hideLogs.length === 1 && hideLogs[0].reason === '욕설로 운영 정책 위반', '숨김 이력은 처음 사유로 하나')
  log('리뷰 숨김(사유 필수·중복 실행 차단) → 신고 처리, 다른 탭의 다른 결과는 최신 상태 안내, 이력은 하나씩')

  // 공개 화면과 평점
  expect((await profileRating()) === ratingBefore, '숨긴 뒤 평점은 리뷰 전으로 돌아간다')
  expect((await member.page.getByTestId(`review-${reviewId}`).count()) === 0, '업체 프로필에 없다')
  expect((await partner.call('GET', '/partner/reviews')).data.content.every(({ id }) => id !== reviewId), '업체의 받은 리뷰에 없다')
  const next = await publishRequest(owner, url)
  const nextOffer = await submitOffer(partner, url, next.requestId, { base: 900000, detail: 100000, conditional: 120000 })
  const card = owner.page.getByRole('article', { name: '가온이사 견적' })
  await owner.page.goto(`${url}/work-spaces/${next.projectId}/quotes/${next.requestId}/offers`)
  expect((await card.getByTestId('rating-summary').innerText()) === ratingBefore, '견적 비교의 평점도 같다')
  await owner.page.goto(`${url}/work-spaces/${projectId}/matches/${matchId}/review`)
  await owner.page.getByTestId('review-hidden').waitFor()
  await owner.page.getByTestId('review-content').filter({ hasText: '욕설이 담긴 리뷰' }).waitFor()
  expect((await owner.page.getByRole('button', { name: '수정', exact: true }).count()) === 0, '작성자는 고칠 수 없다')
  expect((await owner.call('DELETE', `/reviews/${reviewId}`)).status === 409, '작성자의 삭제 차단(원본 보존)')
  log('공개 프로필·견적 카드·업체 목록에서 제외, 평점 복구, 작성자는 읽기만')

  // 운영 통계: 카드의 수가 바뀐 만큼이고, 눌러서 연 목록의 건수와 같다.
  await admin.call('POST', `/admin/reports/${companyReport.data.id}/handle`, { result: 'DISMISSED', reason: '확인했지만 문제 없음' })
  const after = await stats()
  const grown = Object.fromEntries(Object.entries(after.counts).map(([key, value]) => [key, value - before.counts[key]]))
  const expected = { requestsPublished: 2, offersSubmitted: 2, matchesConfirmed: 1, matchesCompleted: 1, matchesCancelled: 0,
    reportsReceived: 3, reportsHandled: 2 }
  expect(Object.entries(expected).every(([key, value]) => grown[key] === value), `통계 증가 ${JSON.stringify(grown)}`)
  for (const key of Object.keys(expected)) {
    await page.goto(`${url}/admin/stats?${period}`)
    const shown = Number((await page.getByTestId(key).innerText()).match(/[\d,]+$/)[0].replaceAll(',', ''))
    expect(shown === after.counts[key], `카드 ${key}`)
    await page.getByTestId(key).click()
    expect((await total()) === shown, `목록과 같은 수 ${key}`)
  }
  await page.goto(`${url}/admin/stats?${period}`)
  await page.getByTestId('stats-period').filter({ hasText: today }).waitFor()
  const row = page.getByTestId(`company-${companyId}`)
  await row.waitFor()
  await shot('21-08-stats')
  for (const name of ['견적 제출', '매칭 확정', '이사 완료', '신고 접수', '신고 처리']) {
    const link = row.getByRole('link', { name: new RegExp(name) })
    const count = Number(await link.innerText())
    await link.click()
    await page.getByTestId('company-filter').waitFor()
    expect((await total()) === count, `업체별 목록과 같은 수 ${name}`)
    await page.goBack()
    await row.waitFor()
  }
  const outside = (await stats(yesterday)).counts
  expect(Object.entries(outside).every(([key, value]) => value === beforeYesterday.counts[key]), '어제 통계는 그대로(오늘 기록은 들어가지 않는다)')
  await pickDate(page.getByLabel('시작일'), kstDate(-400))
  await admin.button('조회').click()
  await page.getByText('기간은 366일까지 고를 수 있어요.').waitFor()
  log('운영 통계: 카드·업체별 수 = 같은 조건의 목록 건수, 기간 경계')

  await page.goto(`${url}/admin`)
  await page.getByText(`신고 기각 · 신고 #${companyReport.data.id}`).waitFor()
  await page.setViewportSize({ width: 390, height: 844 })
  for (const path of ['quotes', `quotes/${requestId}`, 'matches', `matches/${matchId}`, 'reports', `reports/${reviewReport.data.id}`, 'stats']) {
    await page.goto(`${url}/admin/${path}`)
    await page.locator('h1').first().waitFor()
    await page.locator('[aria-label$="불러오는 중"]').waitFor({ state: 'detached' })
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), `모바일 가로 넘침 ${path}`)
  }
  await shot('21-09-mobile')
  log('최근 관리 기록, 모바일')
  console.log(JSON.stringify({ ok: true, requestId, matchId, reviewId, nextOffer }))
} catch (error) {
  for (const [name, session] of Object.entries({ admin, owner, partner })) {
    await session.page.screenshot({ path: `${shots ?? '.'}/admin-operation-failure-${name}.png`, fullPage: true }).catch(() => undefined)
  }
  throw error
} finally {
  await browser.close()
}
