// 테스트 프로필 backend와 실제 FE로 16단계 업체 견적 흐름을 검증한다.
// 요청 게시 → 업체 신규 요청·상세·첨부 → 입력 검증 → 제출 → 다른 업체 접근 차단 → 수정·이력 → 철회 → 목록 반영
// 사용법: node tools/e2e/offer.mjs <화면 주소> <backend 주소> [스크린샷 폴더]
import { chromium } from 'playwright'

import { expect, log, openSession, publishRequest, submitOffer } from './support/quote-session.mjs'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', shots] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })
const owner = await openSession(browser, backend, 1)
const partner = await openSession(browser, backend, 11)
const rival = await openSession(browser, backend, 12)
const { page, button } = partner
const shot = async (name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })

try {
  const { requestId } = await publishRequest(owner, url)
  log('요청 게시')

  await page.goto(`${url}/partner/console/requests`)
  await page.getByText(`요청 #${requestId}`, { exact: false }).waitFor()
  await page.locator(`a[href$="/requests/${requestId}"]`).click()
  await page.getByTestId('partner-inventory-summary').waitFor()
  await page.getByTestId('partner-layout').waitFor()
  const detail = await page.locator('main').innerText()
  expect(detail.includes('서울특별시') && !detail.includes('비밀로') && !detail.includes('1201호'), '주소는 시·도까지만 보인다')
  await shot('16-01-request')
  log('신규 요청 → 상세·이삿짐·배치도, 주소 비공개')

  await page.getByRole('link', { name: '견적 작성하기' }).click()
  await button('견적 확인하기').click()
  await page.getByText('금액을 숫자로 입력해 주세요.').waitFor()
  expect((await page.getByRole('dialog', { name: '견적 제출 확인' }).count()) === 0, '검증 전에는 확인 창이 열리지 않는다')
  log('입력 검증')

  const offerId = await submitOffer(partner, url, requestId, { base: '1,000,000', detail: 150000, conditional: 120000 })
  expect((await page.getByTestId('terms-total').first().innerText()) === '1,150,000원', '조건부 비용은 총액에서 빠진다')
  await shot('16-02-offer')
  log('제출 → 총액 1,150,000원')

  await page.goto(`${url}/partner/console/requests/${requestId}/offer`)
  await page.getByText('이미 견적을 낸 요청이에요.', { exact: false }).waitFor()
  expect((await rival.call('GET', `/partner/quote-offers/${offerId}`)).status === 404, '다른 업체는 견적을 볼 수 없다')
  log('중복 작성 차단·다른 업체 접근 차단')

  await page.goto(`${url}/partner/console/offers/${offerId}`)
  await page.getByRole('link', { name: '견적 수정' }).click()
  await page.getByLabel('기본 비용 (원)').fill('900000')
  await button('견적 확인하기').click()
  await page.getByRole('dialog', { name: '견적 수정 확인' }).getByRole('button', { name: '견적 수정하기' }).click()
  await page.waitForURL(new RegExp(`/offers/${offerId}$`))
  await page.getByTestId('offer-history').getByText('2차 · 수정', { exact: false }).waitFor()
  expect((await page.getByTestId('terms-total').first().innerText()) === '1,050,000원', '수정한 총액')
  log('수정 → 변경 이력')

  await button('견적 철회').click()
  const dialog = page.getByRole('dialog', { name: '견적 철회' })
  await dialog.getByLabel('철회 사유 (선택)').fill('일정이 찼습니다')
  await dialog.getByRole('button', { name: '철회하기' }).click()
  await page.getByTestId('offer-state').filter({ hasText: '철회됨' }).waitFor()
  expect((await page.getByRole('link', { name: '견적 수정' }).count()) === 0, '철회하면 수정할 수 없다')
  await page.goto(`${url}/partner/console/offers`)
  await button('철회됨').click()
  await page.locator(`a[href$="/offers/${offerId}"]`).waitFor()
  await shot('16-03-offers')
  log('철회 → 견적 관리 목록 반영')
  console.log(JSON.stringify({ ok: true, requestId, offerId }))
} catch (error) {
  await page.screenshot({ path: `${shots ?? '.'}/offer-failure.png`, fullPage: true }).catch(() => undefined)
  throw error
} finally {
  await browser.close()
}
