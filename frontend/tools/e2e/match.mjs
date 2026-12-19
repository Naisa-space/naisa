// 테스트 프로필 backend와 실제 FE로 18단계를 이어서 검증한다.
// 견적 비교 → 업체 선택 → 수락 대기 → 업체 수락 → 다른 견적 마감 → 현장 정보 → 취소 요청·거절 → 진행·완료 → 이력
// 그리고 선택 직전 견적 변경, 선택 취소, 업체 거절, 동시 선택, 중복 수락, 확정 뒤 취소, 다른 업체의 접근 차단
// 사용법: node tools/e2e/match.mjs <화면 주소> <backend 주소> [스크린샷 폴더]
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
const PHONE = '010-0000-0000'

/** 확인 창을 열어 동작을 마친다. */
async function act(session, button, dialog, confirm, reason) {
  await session.button(button).click()
  const modal = session.page.getByRole('dialog', { name: dialog })
  if (reason) await modal.getByRole('textbox').fill(reason)
  await modal.getByRole('button', { name: confirm }).click()
  await modal.waitFor({ state: 'hidden' })
}
const state = (session, text) => session.page.getByTestId('match-state').filter({ hasText: text }).waitFor()
async function select(company, total) {
  await page.getByRole('button', { name: `${company} 선택하기` }).click()
  const modal = page.getByRole('dialog', { name: '업체 선택 확인' })
  expect((await modal.getByTestId('terms-total').innerText()) === total, `확인 창 총액 ${total}`)
  await modal.getByLabel('이름', { exact: true }).fill('테스트 고객')
  await modal.getByLabel('연락처').fill(PHONE)
  await modal.getByRole('button', { name: '이 조건으로 선택하기' }).click()
  await modal.waitFor({ state: 'hidden' })
}
async function selected() {
  await page.waitForURL(/\/matches\/\d+$/)
  await state(owner, '수락 대기')
  return Number(page.url().match(/matches\/(\d+)/)[1])
}

try {
  const { projectId, requestId } = await publishRequest(owner, url)
  const offerA = await submitOffer(partnerA, url, requestId, { base: 1000000, detail: 100000, conditional: 120000 })
  const offerB = await submitOffer(partnerB, url, requestId, { base: 1200000, detail: 100000, conditional: 90000 })
  const offers = `${url}/work-spaces/${projectId}/quotes/${requestId}/offers`
  const compare = `${offers}/compare?ids=${offerA},${offerB}`
  const matchUrl = (id) => `${url}/work-spaces/${projectId}/matches/${id}`
  const partnerMatch = (id) => `${url}/partner/console/matches/${id}`

  // 비교 화면을 연 뒤 업체가 견적을 고친다.
  await page.goto(compare)
  await page.getByRole('button', { name: '가온이사 선택하기' }).waitFor()
  const before = (await partnerA.call('GET', `/partner/quote-offers/${offerA}`)).data
  const changed = await partnerA.call('PUT', `/partner/quote-offers/${offerA}`, { revision: before.revision, offer: {
    baseWon: 900000, details: before.details, fixedExtras: [], totalWon: 1000000, conditionalExtras: before.conditionalExtras,
    includedServices: before.includedServices, ...before.transport, validUntilDate: before.validUntilDate,
  } })
  expect(changed.status === 200, `견적 수정: ${changed.code}`)
  await select('가온이사', '1,100,000원')
  await page.getByTestId('stale-notice').filter({ hasText: '수정했어요' }).waitFor()
  await page.getByTestId('compare-total').filter({ hasText: '1,000,000원' }).waitFor()
  await shot(owner, '18-01-revised')
  log('선택 직전 견적 변경 → 최신 금액을 다시 보여 준다')

  await select('가온이사', '1,000,000원')
  const first = await selected()
  expect((await page.getByTestId('company-contact').count()) === 0, '확정 전에는 업체 연락처가 없다')
  await shot(owner, '18-02-waiting')
  await page.goto(compare)
  await page.getByTestId('current-match').waitFor()
  expect((await page.getByRole('button', { name: /선택하기/ }).count()) === 0, '선택 중에는 다른 업체를 고를 수 없다')
  await page.getByRole('link', { name: '매칭 보기' }).click()
  await act(owner, '선택 취소', '업체 선택 취소', '선택 취소하기')
  await state(owner, '취소됨')
  await page.getByRole('link', { name: '다른 견적 보기' }).click()
  await page.waitForURL(/\/offers$/)
  log('업체 선택 → 수락 대기 → 확정 전 선택 취소')

  // 상세에서 고르고 업체가 거절한다.
  await page.goto(`${offers}/${offerB}`)
  await select('나루이사', '1,300,000원')
  const second = await selected()
  await partnerB.page.goto(`${url}/partner/console/matches`)
  await partnerB.page.getByTestId(`match-${second}`).click()
  await partnerB.page.getByText('고객이 수락을 기다리고 있어요').waitFor()
  expect((await partnerB.page.getByTestId('customer-contact').count()) === 0, '확정 전에는 고객 연락처가 없다')
  await act(partnerB, '거절', '매칭 요청 거절', '거절하기', '일정이 겹쳐요')
  await state(partnerB, '업체 거절')
  await page.reload()
  await page.getByTestId('match-ended').filter({ hasText: '일정이 겹쳐요' }).waitFor()
  log('업체 거절과 사유')

  // 두 탭에서 동시에 서로 다른 업체를 고른다.
  const pick = (offerId, offerRevision) => owner.call('POST', `/projects/${projectId}/quote-requests/${requestId}/matches`,
    { selectKey: randomUUID(), offerId, offerRevision, contactName: '테스트 고객', contactPhone: PHONE })
  const picks = await Promise.all([pick(offerA, 2), pick(offerA, 2)])
  expect(picks.map(({ status }) => status).sort().join() === '200,409', `동시 선택: ${picks.map(({ code }) => code)}`)
  const third = picks.find(({ status }) => status === 200).data.id
  log('동시 업체 선택은 하나만 성공')

  // 업체 담당자가 두 탭을 열어 둔다. 한 탭에서 수락하면 다른 탭의 거절은 최신 상태를 보여 준다.
  const secondTab = { page: await partnerA.context.newPage() }
  secondTab.button = (name) => secondTab.page.getByRole('button', { name, exact: true })
  await Promise.all([partnerA.page.goto(partnerMatch(third)), secondTab.page.goto(partnerMatch(third)), page.goto(matchUrl(third))])
  await Promise.all([state(partnerA, '수락 대기'), state(secondTab, '수락 대기'), state(owner, '수락 대기')])
  await shot(partnerA, '18-03-partner-request')
  await secondTab.button('거절').click()
  await act(partnerA, '매칭 수락', '매칭 요청 수락', '수락하고 확정하기')
  await state(partnerA, '매칭 확정')
  await secondTab.page.getByRole('dialog').getByRole('button', { name: '거절하기' }).click()
  await secondTab.page.getByTestId('stale-notice').waitFor()
  await state(secondTab, '매칭 확정')
  const again = await partnerA.call('POST', `/partner/matches/${third}/accept`, {})
  expect(again.status === 200 && again.data.state === 'CONFIRMED', '중복 수락은 지금 상태')
  await secondTab.page.close()
  log('업체 수락, 중복 수락, 먼저 바뀐 상태 안내')

  // 요청자 화면은 새로고침 없이 확정으로 바뀐다(20초 간격).
  await page.getByTestId('match-state').filter({ hasText: '매칭 확정' }).waitFor({ timeout: 30_000 })
  await page.getByTestId('company-contact').filter({ hasText: '가온이사' }).waitFor()
  await shot(owner, '18-04-confirmed')
  const contact = partnerA.page.getByTestId('customer-contact')
  await contact.waitFor()
  const customer = await contact.innerText()
  for (const value of ['테스트 고객', PHONE, '비밀로 152', '1201호', '비밀로 166']) expect(customer.includes(value), `고객 정보 ${value}`)
  await partnerA.page.getByRole('heading', { name: '현장 배치도' }).waitFor()
  await partnerA.page.getByTestId('partner-layout').waitFor()
  await shot(partnerA, '18-05-site')
  log('확정 → 업체 연락처, 고객 상세 주소·현장 배치도')

  await page.goto(offers)
  await page.getByRole('article', { name: '나루이사 견적' }).getByTestId('offer-state').filter({ hasText: '마감됨' }).waitFor()
  await page.getByRole('article', { name: '가온이사 견적' }).getByTestId('offer-state').filter({ hasText: '매칭됨' }).waitFor()
  log('다른 견적 마감')

  for (const path of ['', '/contact', '/layout']) {
    expect((await partnerB.call('GET', `/partner/matches/${third}${path}`)).status === 404, `다른 업체 ${path}`)
  }
  expect((await partnerB.call('GET', `/partner/matches/${second}/contact`)).status === 403, '거절한 업체')
  expect((await stranger.call('GET', `/projects/${projectId}/matches/${third}/contact`)).status === 403, '참여자가 아닌 회원')
  await partnerB.page.goto(partnerMatch(third))
  await partnerB.page.getByText('매칭을 찾을 수 없습니다.').waitFor()
  for (const [session, path] of [[owner, '/matches'], [partnerA, '/partner/matches'], [partnerA, `/partner/matches/${third}`]]) {
    const body = JSON.stringify((await session.call('GET', path)).data)
    expect(!body.includes(PHONE) && !body.includes('비밀로') && !body.includes('1201호'), `${path} 응답에 민감 정보가 없다`)
  }
  log('다른 업체·외부 회원 차단, 목록과 상세 응답에 민감 정보 없음')

  await page.goto(matchUrl(third))
  await act(owner, '취소 요청', '확정된 매칭 취소 요청', '취소 요청하기', '일정이 바뀔 수 있어요')
  await state(owner, '취소 협의 중')
  await partnerA.page.reload()
  await partnerA.page.getByTestId('cancel-request').filter({ hasText: '일정이 바뀔 수 있어요' }).waitFor()
  await shot(partnerA, '18-06-cancel-request')
  await act(partnerA, '취소 거절', '취소 요청 거절', '거절하고 유지하기', '차량을 배정했어요')
  await state(partnerA, '매칭 확정')
  log('확정 후 취소 요청 → 거절 → 확정 유지')

  await partnerA.page.goto(`${url}/partner/console/moves`)
  await partnerA.page.getByTestId(`match-${third}`).click()
  await act(partnerA, '이사 시작', '이사 시작', '시작하기')
  await state(partnerA, '이사 진행 중')
  await page.reload()
  await state(owner, '이사 진행 중')
  expect((await page.getByTestId('match-actions').count()) === 0, '진행 중에는 요청자가 바꿀 수 없다')
  await act(partnerA, '이사 완료', '이사 완료', '완료하기')
  await state(partnerA, '이사 완료')
  await page.reload()
  await state(owner, '이사 완료')
  const history = await page.getByTestId('match-history').innerText()
  expect(history.includes('매칭 수락 업체') && history.includes('취소 요청 고객'), `처리 이력의 주체: ${history}`)
  await shot(owner, '18-07-completed')
  log('이사 진행 → 완료')

  await page.goto(`${url}/work-spaces/${projectId}/matches`)
  await page.getByTestId(`match-${third}`).waitFor()
  expect((await page.getByTestId(/^match-\d+$/).count()) === 3, '워크스페이스 이력 3건')
  await page.getByRole('button', { name: '거절·취소·만료' }).or(page.getByRole('radio', { name: '거절·취소·만료' })).first().click()
  await page.getByTestId(`match-${third}`).waitFor({ state: 'detached' })
  expect((await page.getByTestId(/^match-\d+$/).count()) === 2, '끝난 매칭 2건')
  await page.goto(`${url}/matches`)
  await page.getByTestId(`match-${first}`).click()
  await page.waitForURL(new RegExp(`/matches/${first}$`))
  await partnerA.page.goto(`${url}/partner/console/history`)
  await partnerA.page.getByTestId(`match-${third}`).filter({ hasText: '이사 완료' }).waitFor()
  await shot(partnerA, '18-08-partner-history')
  log('사용자·업체 이력과 상세 이동')

  // 두 번째 이사: 확정 뒤 양쪽이 동의해 취소하면 현장 정보가 닫힌다.
  const next = await publishRequest(owner, url)
  const offerC = await submitOffer(partnerA, url, next.requestId, { base: 700000, detail: 50000, conditional: 30000 })
  await page.goto(`${url}/work-spaces/${next.projectId}/quotes/${next.requestId}/offers/${offerC}`)
  await select('가온이사', '750,000원')
  const fourth = await selected()
  await partnerA.page.goto(partnerMatch(fourth))
  await act(partnerA, '매칭 수락', '매칭 요청 수락', '수락하고 확정하기')
  await contact.waitFor()
  await act(partnerA, '취소 요청', '확정된 매칭 취소 요청', '취소 요청하기', '차량 고장')
  await partnerA.page.getByTestId('cancel-request').filter({ hasText: '고객의 답을 기다리고 있어요' }).waitFor()
  await page.reload()
  await page.getByTestId('cancel-request').filter({ hasText: '업체에서 취소를 요청했어요' }).waitFor()
  await act(owner, '취소 동의', '매칭 취소 동의', '동의하고 취소하기')
  await state(owner, '취소됨')
  await partnerA.page.reload()
  await state(partnerA, '취소됨')
  expect((await contact.count()) === 0, '취소 뒤 고객 정보가 사라진다')
  for (const path of ['/contact', '/layout']) {
    expect((await partnerA.call('GET', `/partner/matches/${fourth}${path}`)).status === 403, `취소 뒤 ${path}`)
  }
  log('확정 후 취소 요청 → 동의 → 접근 차단')

  await page.setViewportSize({ width: 390, height: 844 })
  for (const [path, loaded] of [[matchUrl(third), 'match-state'], [`${url}/matches`, `match-${third}`]]) {
    await page.goto(path)
    // 알림 연결이 계속 열려 있어 networkidle 대신 내용이 그려질 때까지 기다린다.
    await page.getByTestId(loaded).waitFor()
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), `모바일 가로 넘침 ${path}`)
  }
  await page.goto(matchUrl(third))
  await state(owner, '이사 완료')
  await shot(owner, '18-09-mobile')
  log('모바일')
  console.log(JSON.stringify({ ok: true, projectId, requestId, matches: [first, second, third, fourth] }))
} catch (error) {
  for (const [name, session] of Object.entries({ owner, partnerA, partnerB })) {
    await session.page.screenshot({ path: `${shots ?? '.'}/match-failure-${name}.png`, fullPage: true }).catch(() => undefined)
  }
  throw error
} finally {
  await browser.close()
}
