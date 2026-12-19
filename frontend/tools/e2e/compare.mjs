// 테스트 프로필 backend와 실제 FE로 16·17단계를 이어서 검증한다.
// 요청 게시 → 견적 대기 → 업체 두 곳 제출 → 한 업체 수정 → 가격·조건 비교 → 정렬 → 관심 등록 → 철회 → 상태·통계 갱신
// 사용법: node tools/e2e/compare.mjs <화면 주소> <backend 주소> [스크린샷 폴더]
import { chromium } from 'playwright'

import { expect, log, openSession, publishRequest, submitOffer } from './support/quote-session.mjs'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', shots] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })
const owner = await openSession(browser, backend, 1)
const stranger = await openSession(browser, backend, 2)
const partnerA = await openSession(browser, backend, 11)
const partnerB = await openSession(browser, backend, 12)
const { page, button } = owner
const shot = async (name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const card = (company) => page.getByRole('article', { name: `${company} 견적` })
const companies = () => page.getByRole('article').evaluateAll((items) => items.map((item) => item.getAttribute('aria-label')))

try {
  const { projectId, requestId } = await publishRequest(owner, url)
  const list = `${url}/work-spaces/${projectId}/quotes/${requestId}/offers`
  await page.goto(`${url}/work-spaces/${projectId}/quotes/${requestId}`)
  await page.getByRole('link', { name: '받은 견적 보기' }).click()
  await page.getByText('견적을 기다리고 있어요').waitFor()
  log('요청 게시 → 견적 대기')

  const offerA = await submitOffer(partnerA, url, requestId, { base: 1000000, detail: 100000, conditional: 120000 })
  const offerB = await submitOffer(partnerB, url, requestId, { base: 1200000, detail: 100000, conditional: 90000 })
  log('업체 두 곳 제출(110만·130만)')

  await partnerB.page.getByRole('link', { name: '견적 수정' }).click()
  await partnerB.page.getByLabel('기본 비용 (원)').fill('800000')
  await partnerB.button('견적 확인하기').click()
  await partnerB.page.getByRole('dialog', { name: '견적 수정 확인' }).getByRole('button', { name: '견적 수정하기' }).click()
  await partnerB.page.waitForURL(new RegExp(`/offers/${offerB}$`))
  log('한 업체 수정(90만)')

  await page.goto(list)
  const stats = page.getByTestId('offer-stats')
  await stats.waitFor()
  const before = await stats.innerText()
  for (const won of ['900,000원', '1,000,000원', '1,100,000원']) expect(before.includes(won), `통계 ${won}: ${before}`)
  expect((await companies())[0] === '나루이사 견적', '낮은 가격순')
  await button('최근 제출순').click()
  await page.waitForURL(/sort=SUBMITTED/)
  await button('평점순').click()
  await page.getByTestId('rating-notice').waitFor()
  expect((await page.getByText('평점 없음').count()) === 2, '평점이 없으면 평점 없음')
  await button('낮은 가격순').click()
  await shot('17-01-list')
  log('최저 90만·평균 100만·최고 110만, 정렬')

  await page.getByLabel('가온이사 견적 비교에 담기').check()
  await page.getByLabel('나루이사 견적 비교에 담기').check()
  await button('선택한 견적 비교').click()
  await page.getByTestId('compare-total').first().waitFor()
  const totals = await page.getByTestId('compare-total').allInnerTexts()
  expect(totals[0].includes('1,100,000원') && totals[1].includes('900,000원') && totals[1].includes('최저가'), `비교: ${totals}`)
  const table = await page.getByRole('region', { name: '견적 비교표' }).innerText()
  expect(table.includes('사다리차 120,000원') && table.includes('엘리베이터를 쓸 수 없을 때'), '조건부 추가 비용 비교')
  await shot('17-02-compare')
  log('가격·조건 비교')

  await page.goto(`${list}/${offerB}`)
  await page.getByRole('button', { name: '나루이사 관심 견적' }).click()
  await page.getByRole('button', { name: '나루이사 관심 견적', pressed: true }).waitFor()
  await page.goto(list)
  await page.getByLabel('관심 견적만 보기').check()
  expect((await companies()).join() === '나루이사 견적', '관심 견적만 보기')
  log('관심 등록')

  await partnerB.button('견적 철회').click()
  await partnerB.page.getByRole('dialog', { name: '견적 철회' }).getByRole('button', { name: '철회하기' }).click()
  await partnerB.page.getByTestId('offer-state').filter({ hasText: '철회됨' }).waitFor()
  await page.reload()
  await card('나루이사').getByTestId('offer-state').filter({ hasText: '철회됨' }).waitFor()
  const after = await page.getByTestId('offer-stats').innerText()
  expect(after.split('1,100,000원').length === 4 && !after.includes('900,000원'), `철회 뒤 통계: ${after}`)
  expect((await companies()).join() === '가온이사 견적,나루이사 견적', '유효한 견적이 먼저')
  expect((await page.getByLabel('나루이사 견적 비교에 담기').count()) === 0, '철회한 견적은 비교에 담을 수 없다')
  expect((await page.getByRole('button', { name: '나루이사 관심 견적', pressed: true }).count()) === 1, '관심 표시 유지')
  await shot('17-03-withdrawn')
  log('철회 → 상태·통계 갱신')

  const path = `/projects/${projectId}/quote-requests/${requestId}/offers`
  for (const session of [stranger, partnerA]) {
    expect((await session.call('GET', `${path}/${offerA}`)).status === 403, '참여자가 아니면 볼 수 없다')
  }
  expect((await owner.call('GET', `${path}/999999`)).status === 404, '없는 견적')
  await page.setViewportSize({ width: 390, height: 844 })
  await page.goto(list)
  await card('가온이사').waitFor()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), '모바일에서 가로로 넘치지 않는다')
  await shot('17-04-mobile')
  log('접근 차단·모바일')
  console.log(JSON.stringify({ ok: true, projectId, requestId, offerA, offerB }))
} catch (error) {
  await page.screenshot({ path: `${shots ?? '.'}/compare-failure.png`, fullPage: true }).catch(() => undefined)
  throw error
} finally {
  await browser.close()
}
