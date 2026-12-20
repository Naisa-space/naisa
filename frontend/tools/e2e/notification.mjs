// 테스트 프로필 backend와 실제 FE로 19단계를 이어서 검증한다.
// 견적 요청 게시 → 대상 업체 실시간 알림 → 견적 제출 → 사용자 알림 → 업체 선택·수락 → 관련 상세 이동 → 읽음 → 재접속 후 상태
// 그리고 중복 이벤트, 이어 보기, 볼 수 없는 대상 안내, 남의 알림 차단
// 사용법: node tools/e2e/notification.mjs <화면 주소> <backend 주소> [스크린샷 폴더]
import { randomUUID } from 'node:crypto'

import { chromium } from 'playwright'

import { expect, kstDate, log, openSession, publishRequest } from './support/quote-session.mjs'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', shots] = process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })
const owner = await openSession(browser, backend, 1)
const partnerA = await openSession(browser, backend, 11)
const partnerB = await openSession(browser, backend, 12)
const shot = async (session, name) => shots && session.page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const unread = async (session) => (await session.call('GET', '/notifications/unread-count')).data.count
const items = (session, title) => session.page.getByRole('button', { name: title })
const badge = (session, count) => session.page.getByRole('link', { name: `알림, 읽지 않음 ${count}개`, exact: true }).waitFor()

/** 알림 화면을 열고 실시간 연결을 기다린다. */
async function openNotifications(session) {
  const ready = session.page.waitForResponse((response) => response.url().endsWith('/notifications/stream'))
  await session.page.goto(`${url}/notifications`)
  expect((await ready).status() === 200, '실시간 연결')
  await session.page.getByRole('heading', { name: '알림', level: 1 }).waitFor()
}
const offerBody = (base) => ({
  submitKey: randomUUID(),
  offer: {
    baseWon: base, details: [], fixedExtras: [], totalWon: base, conditionalExtras: [], includedServices: ['FULL_PACKING'],
    vehicleSize: 'TON_5', vehicleCount: 1, crewCount: 3, validUntilDate: kstDate(5),
  },
})

try {
  for (const session of [owner, partnerA, partnerB]) {
    const latest = (await session.call('GET', '/notifications?size=1')).data.content[0]
    if (latest) await session.call('POST', '/notifications/read-all', { upToId: latest.id })
  }
  for (const partner of [partnerA, partnerB]) await openNotifications(partner)
  const before = await items(partnerA, '새 견적 요청이 도착했어요').count()
  const { projectId, requestId } = await publishRequest(owner, url)
  await badge(partnerA, 1)
  await badge(partnerB, 1)
  await items(partnerA, '새 견적 요청이 도착했어요').nth(before).waitFor()
  await owner.call('POST', `/projects/${projectId}/quote-requests/${requestId}/publish`)
  expect(await unread(partnerA) === 1, '게시를 반복해도 알림은 하나')
  await shot(partnerA, '19-partner')
  log('게시한 요청이 새로고침 없이 대상 업체 두 곳에 한 번씩 도착')

  await openNotifications(owner)
  const body = offerBody(900000)
  const offerA = (await partnerA.call('POST', `/partner/quote-requests/${requestId}/offers`, body)).data.id
  await partnerA.call('POST', `/partner/quote-requests/${requestId}/offers`, body)
  await partnerB.call('POST', `/partner/quote-requests/${requestId}/offers`, offerBody(950000))
  await badge(owner, 2)
  const received = await items(owner, '가온이사의 견적 900,000원').first()
  await received.waitFor()
  expect(!(await owner.page.locator('main').innerText()).includes('비밀로'), '본문에 주소가 없어야 함')
  await shot(owner, '19-owner')
  await received.click()
  await owner.page.waitForURL(`${url}/work-spaces/${projectId}/quotes/${requestId}/offers/${offerA}`)
  await badge(owner, 1)
  log('견적마다 사용자 알림 하나, 누르면 견적 상세로 이동하고 개수가 줄어듦')

  const matches = `/projects/${projectId}/quote-requests/${requestId}/matches`
  const match = (await owner.call('POST', matches, {
    selectKey: randomUUID(), offerId: offerA, offerRevision: 1, contactName: '테스트 고객', contactPhone: '010-0000-0000',
  })).data
  await badge(partnerA, 2)
  await items(partnerA, '매칭 요청이 도착했어요').first().click()
  await partnerA.page.waitForURL(`${url}/partner/console/matches/${match.id}`)
  expect(await unread(partnerB) === 1, '선택되지 않은 업체에는 알리지 않음')
  await partnerA.call('POST', `/partner/matches/${match.id}/accept`, {})
  await badge(owner, 2)
  await owner.page.getByRole('link', { name: /^알림/ }).click()
  await items(owner, '업체가 매칭을 수락했어요').first().click()
  await owner.page.waitForURL(`${url}/work-spaces/${projectId}/matches/${match.id}`)
  log('선택·수락이 상대에게 도착하고 매칭 상세로 이동')

  // 다른 업체와 확정돼 더는 볼 수 없는 요청
  await items(partnerB, '새 견적 요청이 도착했어요').first().click()
  await partnerB.page.getByText('모집이 끝났거나 더는 우리 업체의 대상이 아닌 견적 요청이에요.').waitFor()
  expect(partnerB.page.url() === `${url}/notifications`, '볼 수 없으면 이동하지 않음')
  await shot(partnerB, '19-blocked')
  log('볼 수 없게 된 대상은 이동하지 않고 안내')

  // 접속하지 않은 동안 온 알림
  await owner.page.goto('about:blank')
  await partnerA.call('POST', `/partner/matches/${match.id}/cancel-request`, { reason: '차량 고장' })
  const expected = await unread(owner)
  await openNotifications(owner)
  await badge(owner, expected)
  await items(owner, '매칭 취소 요청이 왔어요').first().waitFor()
  expect(!(await owner.page.locator('main').innerText()).includes('차량 고장'), '취소 사유는 본문에 없음')
  await owner.button('모두 읽음').click()
  await owner.page.getByRole('link', { name: '알림', exact: true }).waitFor()
  await owner.page.reload()
  await items(owner, '매칭 취소 요청이 왔어요').first().waitFor()
  await owner.page.getByRole('link', { name: '알림', exact: true }).waitFor()
  expect(await unread(owner) === 0, '재접속 후에도 읽음 유지')
  log('놓친 알림을 재접속 때 받고 읽음 상태를 유지')

  // 보이지 않는 탭은 연결을 끊고, 다시 보이면 그동안의 알림을 채운다.
  const setHidden = (hidden) => owner.page.evaluate((value) => {
    Object.defineProperty(document, 'hidden', { value, configurable: true })
    document.dispatchEvent(new Event('visibilitychange'))
  }, hidden)
  await setHidden(true)
  await owner.call('POST', `/projects/${projectId}/matches/${match.id}/cancel-request/reject`, {})
  await partnerA.call('POST', `/partner/matches/${match.id}/start`, {})
  await setHidden(false)
  await items(owner, '이사가 시작됐어요').first().waitFor()
  await badge(owner, 1)
  // 앞서 돌린 시나리오의 같은 제목 알림이 남아 있을 수 있어 화면은 서버의 첫 페이지와 비교한다.
  const started = (await owner.call('GET', '/notifications?size=20')).data.content.filter(({ type }) => type === 'MATCH_STARTED')
  expect(started.filter(({ target }) => target.matchId === match.id).length === 1, '이사 시작 알림은 하나')
  expect(await items(owner, '이사가 시작됐어요').count() === started.length, '다시 연결해도 중복 없음')
  log('다시 연결하면 목록과 개수를 채우고 중복이 없음')

  const mine = (await owner.call('GET', '/notifications?size=1')).data.content[0]
  const stolen = await partnerB.call('POST', `/notifications/${mine.id}/read`)
  expect(stolen.status === 404 && await unread(owner) === 1, '남의 알림은 읽을 수 없음')
  log('다른 회원의 알림 접근 차단')
} catch (error) {
  for (const [name, session] of Object.entries({ owner, partnerA, partnerB })) await shot(session, `19-fail-${name}`)
  throw error
} finally {
  await browser.close()
}
