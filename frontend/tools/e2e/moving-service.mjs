// 테스트 프로필 backend와 실제 FE로 이사 견적·업체 매칭 전체 흐름(12~21단계)을 한 번에 이어서 검증한다.
// 업체 신청 → 관리자 승인 → 이삿짐 목록 → 견적 요청 게시 → 업체 두 곳 제출 → 비교·선택 → 수락 → 현장 배치도
// → 이사 진행·완료 → 리뷰 → 관리자 견적·매칭 현황과 신고 처리
// 주소 검색 창(카카오 우편번호)은 막고 직접 입력한다. 신고 접수 화면은 없어 API로 접수한다.
// 사용법: node tools/e2e/moving-service.mjs <화면 주소> <backend 주소> [스크린샷 폴더]
import { chromium } from 'playwright'

import { expect, kstDate, log, openSession, pickDate, pickOption, submitOffer } from './support/quote-session.mjs'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', shots] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })
const owner = await openSession(browser, backend, 1)
const admin = await openSession(browser, backend, 3)
const rival = await openSession(browser, backend, 12)
// 이 시나리오에서 처음 신청하는 회원. 승인되면 PARTNER가 된다.
const company = await openSession(browser, backend, 13)
const NAME = '한빛이사'
const PHONE = '010-0000-0000'
const PRIVATE = ['비밀로', '1201호', '테스트 고객', PHONE]
const PDF = Buffer.from('%PDF-1.7\n사업자등록증\n%%EOF')
const { page, button } = owner
const shot = async (session, name) => shots && session.page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const state = (session, text) => session.page.getByTestId('match-state').filter({ hasText: text }).waitFor()

async function act(session, name, dialog, confirm) {
  await session.button(name).click()
  const modal = session.page.getByRole('dialog', { name: dialog })
  await modal.getByRole('button', { name: confirm }).click()
  await modal.waitFor({ state: 'hidden' })
}
/** 화면 본문에 고객의 주소·연락처가 없다. */
async function expectNoPrivate(session, where) {
  const text = await session.page.locator('main').innerText()
  expect(text.length > 0 && PRIVATE.every((value) => !text.includes(value)), `${where}에 고객 정보가 없다`)
}
async function fillLocation(legend, postal, address, region) {
  await page.getByRole('group', { name: legend }).getByRole('button', { name: '주소 검색' }).click()
  await page.getByText('주소 검색을 불러오지 못했어요.', { exact: false }).first().waitFor()
  await page.getByLabel(`${legend} 우편번호`).fill(postal)
  await page.getByLabel(`${legend} 주소`, { exact: true }).fill(address)
  await pickOption(page.getByLabel(`${legend} 지역`), region)
}
async function fillCondition(legend, floor, elevator, parking) {
  await page.getByLabel(`${legend} 층수`).fill(String(floor))
  await page.getByRole('group', { name: `${legend} 엘리베이터` }).getByLabel(elevator).check()
  await page.getByRole('group', { name: `${legend} 주차` }).getByLabel(parking).check()
}

try {
  // 역할별 화면 접근: 승인 전 회원은 업체 화면도 관리자 화면도 열 수 없다.
  await company.page.goto(`${url}/partner/console`)
  await company.page.waitForURL(/\/partner\/apply$/)
  for (const session of [owner, rival]) {
    await session.page.goto(`${url}/admin/applications`)
    await session.page.waitForURL((current) => current.pathname === '/')
  }
  log('승인 전 회원의 업체 화면 → 신청 화면, 일반 회원·업체의 관리자 화면 → 홈')

  await company.page.getByLabel('업체명').fill(NAME)
  await company.button('신청 시작하기').click()
  await company.page.getByLabel('사업자등록번호').fill('124-81-00552')
  await company.page.getByLabel('대표자명').fill('김대표')
  await company.page.getByLabel('업체 연락처').fill('010-0000-0013')
  await company.page.getByLabel('사업장 주소').fill('서울시 강남구 테헤란로 1')
  await company.button('사업자 정보 저장').click()
  await company.page.getByText('사업자 정보를 저장했어요.').waitFor()
  await company.page.getByLabel('증빙 파일 선택').setInputFiles({ name: '등록증.pdf', mimeType: 'application/pdf', buffer: PDF })
  await company.page.getByText('등록증.pdf').waitFor()
  await company.button('심사 요청하기').click()
  await company.page.waitForURL(/\/partner\/status$/)
  await company.page.goto(`${url}/partner/console`)
  await company.page.waitForURL(/\/partner\/status$/)

  await admin.page.goto(`${url}/admin/applications?status=PENDING`)
  await admin.page.getByRole('link', { name: NAME }).click()
  await admin.page.getByRole('heading', { name: NAME }).waitFor()
  await admin.button('승인').click()
  await admin.page.getByRole('dialog', { name: '가입 승인' }).getByRole('button', { name: '승인하기' }).click()
  await admin.page.getByTestId('review-status').filter({ hasText: '승인 완료' }).waitFor()
  await company.button('심사 결과 다시 확인').click()
  await company.page.getByRole('link', { name: '업체 관리로 이동' }).click()
  await company.page.waitForURL(/\/partner\/console$/)
  await company.page.goto(`${url}/partner/console/settings`)
  await company.page.getByLabel('서울특별시', { exact: true }).check()
  await company.button('지역 저장').click()
  await company.page.getByText('서비스 지역 1곳을 저장했어요.').waitFor()
  await shot(company, '22-01-approved')
  log('업체 신청 → 관리자 승인 → 업체 대시보드·서비스 지역')

  // 요청자: 배치한 가구를 이삿짐으로 가져와 하나를 빼고 요청에 붙인다.
  await owner.context.route('**/postcode.v2.js', (route) => route.abort())
  await page.goto(`${url}/work-spaces`)
  await button('새 워크스페이스').first().click()
  await page.getByLabel('워크스페이스 이름').fill('전체 흐름 E2E 집')
  await button('만들고 이동하기').click()
  await page.waitForURL(/\/work-spaces\/\d+(?:\?|$)/)
  const projectId = page.url().match(/work-spaces\/(\d+)/)[1]
  await button('예시 평면도로 시작하기').click()
  await page.getByText('서버에 저장됨').waitFor()
  await page.goto(`${url}/work-spaces/${projectId}/moving-items`)
  await button('보유 가구 가져오기').click()
  await page.getByText('보유 가구 6개를 이삿짐 목록에 추가했어요.').waitFor()
  await page.getByRole('switch').first().click()
  await page.getByRole('switch', { checked: false }).first().waitFor()
  await page.reload()
  await page.getByRole('switch', { checked: false }).first().waitFor()
  expect((await page.getByRole('switch').count()) === 6, '이삿짐 6개')

  await page.goto(`${url}/work-spaces/${projectId}/quotes`)
  await button('견적 요청 작성하기').click()
  await page.waitForURL(/\/quotes\/\d+\/edit/)
  const requestId = Number(page.url().match(/quotes\/(\d+)/)[1])
  await fillLocation('출발지', '06236', '서울 강남구 비밀로 152', '서울특별시')
  await page.getByLabel('출발지 상세 주소').fill('1201호')
  await fillLocation('도착지', '13529', '경기 성남시 비밀로 166', '경기도')
  await button('저장하고 다음').click()
  await pickDate(page.getByLabel('이사 예정일'), kstDate(10))
  await page.getByLabel('오전 (8~12시)').check()
  await button('저장하고 다음').click()
  await fillCondition('출발지', 12, '사용 가능', '주차 가능')
  await fillCondition('도착지', 3, '없음·사용 불가', '제한적(협의 필요)')
  await button('저장하고 다음').click()
  await page.getByLabel('가정 이사').check()
  await page.getByLabel('포장 이사', { exact: true }).check()
  await button('저장하고 다음').click()
  const attached = page.getByTestId('attach-inventory-summary')
  await attached.waitFor()
  expect((await attached.innerText()).includes('이사 대상 5개'), `뺀 이삿짐은 세지 않는다: ${await attached.innerText()}`)
  await button('저장하고 다음').click()
  await button('견적 요청 게시하기').click()
  await page.getByRole('dialog', { name: '견적 요청 게시' }).getByRole('button', { name: '게시하기' }).click()
  await page.getByTestId('quote-status').filter({ hasText: '견적 모집 중' }).waitFor()
  log('이삿짐 목록 → 견적 요청 작성·게시')

  // 업체 두 곳: 목록에서 찾아 들어가 제출한다. 확정 전 화면에는 고객 정보가 없다.
  for (const session of [company, rival]) {
    await session.page.goto(`${url}/partner/console/requests`)
    await session.page.locator(`a[href$="/requests/${requestId}"]`).first().waitFor()
    await expectNoPrivate(session, '신규 요청 목록')
    await session.page.goto(`${url}/partner/console/requests/${requestId}`)
    await session.page.getByRole('heading', { name: '이사 조건' }).waitFor()
    await expectNoPrivate(session, '요청 상세')
  }
  const offerA = await submitOffer(company, url, requestId, { base: 900000, detail: 100000, conditional: 120000 })
  const offerB = await submitOffer(rival, url, requestId, { base: 1200000, detail: 100000, conditional: 90000 })
  await rival.page.goto(`${url}/partner/console/offers/${offerA}`)
  await rival.page.getByText('견적을 찾을 수 없', { exact: false }).waitFor()
  expect(!(await rival.page.locator('main').innerText()).includes('1,000,000'), '경쟁 업체 견적은 보이지 않는다')
  log('업체 두 곳 제출, 서로의 견적과 고객 정보는 볼 수 없다')

  // 비교 → 선택
  const offers = `${url}/work-spaces/${projectId}/quotes/${requestId}/offers`
  await page.goto(offers)
  await page.getByLabel(`${NAME} 견적 비교에 담기`).check()
  await page.getByLabel('나루이사 견적 비교에 담기').check()
  await button('선택한 견적 비교').click()
  await page.getByTestId('compare-total').first().waitFor()
  const totals = (await page.getByTestId('compare-total').allInnerTexts()).join()
  expect(totals.includes('1,000,000원') && totals.includes('1,300,000원') && totals.includes('최저가'), `비교: ${totals}`)
  expect((await page.getByRole('region', { name: '견적 비교표' }).innerText()).includes('엘리베이터를 쓸 수 없을 때'), '조건 비교')
  await shot(owner, '22-02-compare')
  await page.getByRole('button', { name: `${NAME} 선택하기` }).click()
  const confirm = page.getByRole('dialog', { name: '업체 선택 확인' })
  await confirm.getByLabel('이름', { exact: true }).fill('테스트 고객')
  await confirm.getByLabel('연락처').fill(PHONE)
  await confirm.getByRole('button', { name: '이 조건으로 선택하기' }).click()
  await page.waitForURL(/\/matches\/\d+$/)
  await state(owner, '수락 대기')
  const matchId = Number(page.url().match(/matches\/(\d+)/)[1])
  log('가격·조건 비교 → 업체 선택')

  // 수락 전에는 막힌 고객 정보와 현장 배치도가 수락 뒤 선택된 업체에만 열린다.
  const site = `/partner/matches/${matchId}`
  expect((await company.call('GET', `${site}/layout`)).status === 403, '수락 전 배치도')
  await company.page.goto(`${url}/partner/console/matches`)
  await company.page.getByTestId(`match-${matchId}`).click()
  await state(company, '수락 대기')
  await expectNoPrivate(company, '수락 전 매칭')
  await act(company, '매칭 수락', '매칭 요청 수락', '수락하고 확정하기')
  await state(company, '매칭 확정')
  const contact = company.page.getByTestId('customer-contact')
  await contact.waitFor()
  const customer = await contact.innerText()
  expect(PRIVATE.every((value) => customer.includes(value)), `확정 뒤 고객 정보: ${customer}`)
  await company.page.getByTestId('partner-layout').waitFor()
  await shot(company, '22-03-site')
  expect((await rival.call('GET', `${site}/layout`)).status === 404, '선택되지 않은 업체의 배치도')
  await page.goto(offers)
  await page.getByRole('article', { name: '나루이사 견적' }).getByTestId('offer-state').filter({ hasText: '마감됨' }).waitFor()
  expect((await rival.call('GET', `/partner/quote-offers/${offerB}`)).data.state === 'CLOSED', '나머지 견적 마감')
  log('업체 수락 → 매칭 확정, 선택된 업체만 현장 배치도 조회')

  await act(company, '이사 시작', '이사 시작', '시작하기')
  await state(company, '이사 진행 중')
  await act(company, '이사 완료', '이사 완료', '완료하기')
  await state(company, '이사 완료')
  log('이사 진행 → 완료')

  // 요청자의 알림에서 완료까지의 변화를 확인하고 리뷰를 쓴다.
  const types = (await owner.call('GET', '/notifications?size=100')).data.content
    .filter(({ target }) => target.matchId === matchId || target.requestId === requestId).map(({ type }) => type).sort()
  expect(types.join() === 'MATCH_ACCEPTED,MATCH_COMPLETED,MATCH_STARTED,OFFER_RECEIVED,OFFER_RECEIVED',
    `견적 2건·수락·진행·완료 알림: ${types}`)
  await page.goto(`${url}/work-spaces/${projectId}/matches/${matchId}/review`)
  const form = page.getByRole('form', { name: '리뷰 작성' })
  await form.getByRole('radio', { name: /^5점/ }).check({ force: true })
  await page.getByLabel('리뷰 내용').fill('시간을 잘 지켜 주셨어요')
  await button('리뷰 등록하기').click()
  await page.getByTestId('review-notice').filter({ hasText: '등록했어요' }).waitFor()
  const companyId = (await owner.call('GET', `/projects/${projectId}/matches/${matchId}`)).data.company.id
  await page.goto(`${url}/partners/${companyId}`)
  await page.getByTestId('rating-summary').first().filter({ hasText: '평점 5.0 · 리뷰 1개' }).waitFor()
  await company.page.goto(`${url}/partner/console/reviews`)
  await company.page.getByText('시간을 잘 지켜 주셨어요').waitFor()
  log('알림 확인 → 리뷰 작성 → 업체 프로필·업체 리뷰 관리에 반영')

  // 관리자: 견적·매칭 현황 → 신고 처리
  await admin.page.goto(`${url}/admin/quotes`)
  await admin.page.getByRole('link', { name: `요청 #${requestId}` }).click()
  await admin.page.getByTestId(`offer-${offerA}`).getByText('매칭됨').waitFor()
  await expectNoPrivate(admin, '관리자 견적 상세')
  await admin.page.goto(`${url}/admin/matches`)
  await admin.page.getByTestId(`match-${matchId}`).getByText('이사 완료').waitFor()
  await admin.page.getByRole('link', { name: `매칭 #${matchId}` }).click()
  await admin.page.getByTestId('match-history').getByText('매칭 수락').waitFor()
  const report = await owner.call('POST', '/reports', { targetType: 'COMPANY', targetId: companyId, reason: 'FALSE_INFORMATION' })
  expect(report.status === 200, `신고 접수: ${report.code}`)
  await admin.page.goto(`${url}/admin/reports?status=RECEIVED`)
  await admin.page.getByRole('link', { name: `신고 #${report.data.id}` }).click()
  await admin.button('신고 처리하기').click()
  const handle = admin.page.getByRole('dialog', { name: '신고 처리' })
  await handle.getByRole('radio', { name: /기각/ }).check()
  await handle.getByLabel('처리 사유').fill('확인했지만 문제가 없습니다')
  await handle.getByRole('button', { name: '처리하기', exact: true }).click()
  await admin.page.getByTestId('report-status').filter({ hasText: '기각' }).waitFor()
  await shot(admin, '22-04-report')
  log('관리자 견적·매칭 현황 → 신고 처리')
  console.log(JSON.stringify({ ok: true, projectId, requestId, matchId, offers: [offerA, offerB] }))
} catch (error) {
  for (const [name, session] of Object.entries({ owner, admin, company, rival })) {
    await session.page.screenshot({ path: `${shots ?? '.'}/moving-service-failure-${name}.png`, fullPage: true }).catch(() => undefined)
  }
  throw error
} finally {
  await browser.close()
}
