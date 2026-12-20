// 테스트 프로필 backend와 실제 FE로 20단계를 이어서 검증한다.
// 매칭 완료 → 리뷰·평점 작성 → 업체 프로필과 견적 비교에 반영 → 업체 답변 → 사용자 리뷰 수정·삭제 → 평점 재집계
// 그리고 완료 전 작성, 다른 탭의 중복 작성, 다른 회원의 수정, 다른 업체의 답변 차단
// 사용법: node tools/e2e/review.mjs <화면 주소> <backend 주소> [스크린샷 폴더]
import { randomUUID } from 'node:crypto'

import { chromium } from 'playwright'

import { expect, log, openSession, publishRequest, submitOffer } from './support/quote-session.mjs'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', shots] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })
const owner = await openSession(browser, backend, 1)
const stranger = await openSession(browser, backend, 2)
const partnerA = await openSession(browser, backend, 11)
const partnerB = await openSession(browser, backend, 12)
const { page } = owner
const shot = async (session, name) => shots && session.page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const PRICES = { base: 1000000, detail: 100000, conditional: 120000 }
const SCRIPT = '<img src=x onerror="window.hacked=1">꼼꼼했어요'

try {
  const { projectId, requestId } = await publishRequest(owner, url)
  const offerId = await submitOffer(partnerA, url, requestId, PRICES)
  const selected = await owner.call('POST', `/projects/${projectId}/quote-requests/${requestId}/matches`,
    { selectKey: randomUUID(), offerId, offerRevision: 1, contactName: '테스트 고객', contactPhone: '010-0000-0000' })
  expect(selected.status === 200, `업체 선택: ${selected.status}`)
  const matchId = selected.data.id
  const companyId = selected.data.company.id
  const before = selected.data.company
  const matchUrl = `${url}/work-spaces/${projectId}/matches/${matchId}`
  const api = `/projects/${projectId}/matches/${matchId}/review`
  await partnerA.call('POST', `/partner/matches/${matchId}/accept`, {})
  expect((await owner.call('POST', api, { rating: 5, content: '아직' })).status === 409, '완료 전 작성 차단')
  await page.goto(`${matchUrl}/review`)
  await page.getByTestId('review-unavailable').filter({ hasText: '이사를 마친 뒤에' }).waitFor()
  await partnerA.call('POST', `/partner/matches/${matchId}/start`, {})
  await partnerA.call('POST', `/partner/matches/${matchId}/complete`, {})
  log('이사를 마치기 전에는 쓸 수 없다')

  // 다른 업체의 견적과 나란히 비교할 두 번째 이사
  const next = await publishRequest(owner, url)
  const offerA = await submitOffer(partnerA, url, next.requestId, PRICES)
  const offerB = await submitOffer(partnerB, url, next.requestId, { ...PRICES, base: 1200000 })
  const offers = `${url}/work-spaces/${next.projectId}/quotes/${next.requestId}/offers`
  const card = page.getByRole('article', { name: '가온이사 견적' })
  /** 견적 카드·비교표·프로필이 같은 평점을 보여 준다. */
  async function expectRating(text) {
    await page.goto(offers)
    await card.getByTestId('rating-summary').filter({ hasText: text }).waitFor()
    await page.goto(`${offers}/compare?ids=${offerA},${offerB}`)
    await page.getByRole('row', { name: /^평점/ }).filter({ hasText: text }).waitFor()
    await page.goto(`${url}/partners/${companyId}`)
    await page.getByTestId('rating-summary').filter({ hasText: text }).waitFor()
  }
  const average = (rating) => {
    const count = before.reviewCount + 1
    return `평점 ${(((before.rating ?? 0) * before.reviewCount + rating) / count).toFixed(1)} · 리뷰 ${count}개`
  }
  const previous = before.rating === null ? '평점 없음' : `평점 ${before.rating.toFixed(1)} · 리뷰 ${before.reviewCount}개`
  await expectRating(previous)

  // 매칭 이력에서 들어와 쓴다. 다른 탭도 작성 화면을 열어 둔다.
  await page.goto(`${url}/work-spaces/${projectId}/matches`)
  await page.getByRole('link', { name: '가온이사 리뷰 쓰기·보기' }).click()
  const form = page.getByRole('form', { name: '리뷰 작성' })
  await form.waitFor()
  const tab = await owner.context.newPage()
  await tab.goto(`${matchUrl}/review`)
  await tab.getByRole('form', { name: '리뷰 작성' }).waitFor()
  await owner.button('리뷰 등록하기').click()
  await page.getByText('평점을 골라 주세요.').waitFor()
  await form.getByRole('radio', { name: /^4점/ }).check({ force: true })
  await page.getByLabel('리뷰 내용').fill(SCRIPT)
  await shot(owner, '20-01-write')
  // 저장을 붙잡아 두고 그동안 입력이 잠기는지 본다.
  let release
  const held = new Promise((resolve) => { release = resolve })
  await page.route('**/matches/*/review', async (route) => {
    if (route.request().method() === 'POST') await held
    await route.continue()
  })
  await owner.button('리뷰 등록하기').dblclick()
  await page.getByRole('button', { name: '저장 중' }).waitFor()
  expect(await page.getByLabel('리뷰 내용').isDisabled() && await form.getByRole('radio', { name: /^1점/ }).isDisabled(), '저장 중 입력 잠금')
  release()
  await page.getByTestId('review-notice').filter({ hasText: '등록했어요' }).waitFor()
  await page.unroute('**/matches/*/review')
  await tab.getByRole('radio', { name: /^1점/ }).check({ force: true })
  await tab.getByLabel('리뷰 내용').fill('다른 탭')
  await tab.getByRole('button', { name: '리뷰 등록하기' }).click()
  await tab.getByTestId('review-notice').filter({ hasText: '이미 리뷰를' }).waitFor()
  await tab.getByTestId('review-content').filter({ hasText: '꼼꼼했어요' }).waitFor()
  await tab.close()
  const review = (await owner.call('GET', api)).data.review
  log('리뷰 작성, 다른 탭의 중복 작성은 쓴 리뷰를 보여 준다')

  await expectRating(average(4))
  expect((await page.getByTestId(`review-${review.id}`).getByTestId('review-content').innerText()) === SCRIPT, '본문은 글자 그대로')
  expect((await page.evaluate(() => window.hacked)) === undefined, 'HTML을 실행하지 않는다')
  await shot(owner, '20-02-profile')
  await page.goto(offers)
  await card.getByRole('link', { name: '가온이사 견적 상세 보기' }).click()
  await shot(owner, '20-03-offer')
  await page.getByRole('link', { name: '업체 프로필·리뷰' }).click()
  await page.waitForURL(new RegExp(`/partners/${companyId}$`))
  await page.getByRole('button', { name: '돌아가기' }).click()
  await page.waitForURL(new RegExp(`/offers/${offerA}$`))
  log('견적 카드·비교표·프로필에 평점 반영, 견적 상세 ↔ 업체 프로필')

  for (const session of [stranger, partnerA, partnerB]) {
    expect((await session.call('PUT', `/reviews/${review.id}`, { rating: 1, content: '조작' })).status === 403, '다른 회원의 수정')
    expect((await session.call('GET', api)).status === 403, '다른 회원의 매칭 리뷰 조회')
  }
  expect((await partnerB.call('PUT', `/partner/reviews/${review.id}/answer`, { content: '남의 리뷰' })).status === 404, '다른 업체의 답변')
  expect((await partnerB.call('GET', '/partner/reviews')).data.content.every(({ id }) => id !== review.id), '다른 업체의 목록')
  const body = JSON.stringify((await stranger.call('GET', `/partner-companies/${companyId}/reviews`)).data)
  expect(!/테스트 고객|010-0000|비밀로|projectId|matchId|authorId/.test(body), '공개 리뷰에 요청자 정보가 없다')
  log('다른 회원의 수정·다른 업체의 답변 차단, 공개 리뷰에 개인정보 없음')

  await partnerA.page.goto(`${url}/partner/console/reviews?filter=waiting`)
  const received = partnerA.page.getByTestId(`review-${review.id}`)
  await received.getByRole('button', { name: '답변 쓰기' }).click()
  await received.getByLabel('답변', { exact: true }).fill('감사합니다.\n또 찾아 주세요.')
  await received.getByRole('button', { name: '답변 저장하기' }).click()
  await received.waitFor({ state: 'detached' })
  await partnerA.page.getByText('답변 완료', { exact: true }).click()
  await received.getByRole('button', { name: '답변 수정' }).click()
  await received.getByLabel('답변', { exact: true }).fill('이용해 주셔서 감사합니다.')
  // 저장은 됐지만 목록 재조회가 실패해도 목록이 남고, 다시 고칠 때 방금 저장한 답변에서 시작한다.
  await partnerA.page.route('**/api/partner/reviews?*', (route) => route.abort())
  await received.getByRole('button', { name: '답변 저장하기' }).click()
  await partnerA.page.getByRole('button', { name: '다시 시도' }).waitFor()
  await received.getByTestId('review-answer').filter({ hasText: '이용해 주셔서' }).waitFor()
  await received.getByRole('button', { name: '답변 수정' }).click()
  const draft = received.getByLabel('답변', { exact: true })
  expect((await draft.inputValue()) === '이용해 주셔서 감사합니다.', '저장한 답변에서 다시 편집')
  await draft.fill('작성 중인 답변')
  await partnerA.page.getByRole('button', { name: '다시 시도' }).click()
  await partnerA.page.getByRole('button', { name: '다시 시도' }).waitFor()
  await partnerA.page.unroute('**/api/partner/reviews?*')
  await partnerA.page.getByRole('button', { name: '다시 시도' }).click()
  await partnerA.page.getByRole('button', { name: '다시 시도' }).waitFor({ state: 'detached' })
  expect((await draft.inputValue()) === '작성 중인 답변', '재조회 실패와 재시도 뒤에도 작성 중인 답변 유지')
  await received.getByRole('button', { name: '취소' }).click()
  await shot(partnerA, '20-04-answer')
  log('업체 답변 작성 → 수정')

  await page.goto(matchUrl)
  await page.getByRole('link', { name: '업체 리뷰 쓰기·보기' }).click()
  await page.getByTestId('review-answer').filter({ hasText: '이용해 주셔서' }).waitFor()
  await owner.button('수정').click()
  await page.getByRole('radio', { name: /^2점/ }).check({ force: true })
  await page.getByLabel('리뷰 내용').fill('다시 생각해 보니 아쉬웠어요')
  await owner.button('수정 저장하기').click()
  await page.getByTestId('review-notice').filter({ hasText: '수정했어요' }).waitFor()
  await page.getByTestId('review-answer').waitFor()
  await expectRating(average(2))
  log('리뷰 수정 → 평점 재집계, 업체 답변 유지')

  await page.setViewportSize({ width: 390, height: 844 })
  for (const [session, path, ready] of [[owner, `${matchUrl}/review`, 'review-content'], [owner, `${url}/partners/${companyId}`, 'rating-summary'],
    [partnerA, `${url}/partner/console/reviews`, `review-${review.id}`]]) {
    await session.page.setViewportSize({ width: 390, height: 844 })
    await session.page.goto(path)
    await session.page.getByTestId(ready).first().waitFor()
    expect(await session.page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), `모바일 가로 넘침 ${path}`)
  }
  await page.goto(`${matchUrl}/review`)
  await page.getByTestId('review-content').waitFor()
  await shot(owner, '20-05-mobile')
  log('모바일')

  await owner.button('삭제').click()
  await page.getByRole('dialog', { name: '리뷰 삭제' }).getByRole('button', { name: '삭제하기' }).click()
  await page.getByTestId('review-notice').filter({ hasText: '삭제했어요' }).waitFor()
  await form.waitFor()
  await page.setViewportSize({ width: 1440, height: 900 })
  await expectRating(previous)
  log('리뷰 삭제 → 평점 재집계, 다시 쓸 수 있다')
  console.log(JSON.stringify({ ok: true, projectId, matchId, reviewId: review.id }))
} catch (error) {
  for (const [name, session] of Object.entries({ owner, partnerA })) {
    await session.page.screenshot({ path: `${shots ?? '.'}/review-failure-${name}.png`, fullPage: true }).catch(() => undefined)
  }
  throw error
} finally {
  await browser.close()
}
