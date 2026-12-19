// 16·17단계 견적 E2E가 함께 쓰는 로그인·API 호출·요청 게시 준비.
import { randomUUID } from 'node:crypto'

export function expect(condition, message) {
  if (!condition) throw new Error(message)
}

export const log = (step) => console.log(`✓ ${step}`)
export const kstDate = (days) => new Date(Date.now() + 9 * 3600_000 + days * 86_400_000).toISOString().slice(0, 10)

/** 테스트 로그인한 브라우저 세션. call은 같은 회원으로 API를 직접 부른다. */
export async function openSession(browser, backend, userId) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const login = await context.request.get(`${backend}/test/login/${userId}`)
  if (!login.ok()) throw new Error(`테스트 로그인 실패: ${login.status()}`)
  const { accessToken } = await login.json()
  const page = await context.newPage()
  const button = (name) => page.getByRole('button', { name, exact: true })
  async function call(method, path, body) {
    const csrf = await (await context.request.get(`${backend}/api/auth/csrf`)).json()
    const response = await context.request.fetch(`${backend}/api${path}`, {
      method,
      headers: { Authorization: `Bearer ${accessToken}`, 'X-XSRF-TOKEN': csrf.data.token },
      data: body,
    })
    const json = await response.json()
    return { status: response.status(), code: json.code, data: json.data }
  }
  return { context, page, button, call }
}

/** 예시 평면도와 이삿짐이 있는 워크스페이스를 만들고 서울 → 경기 가정 이사 요청을 게시한다. */
export async function publishRequest(owner, url) {
  const { page, button, call } = owner
  await page.goto(`${url}/work-spaces`)
  await button('새 워크스페이스').first().click()
  await page.getByLabel('워크스페이스 이름').fill('견적 비교 E2E 집')
  await button('만들고 이동하기').click()
  await page.waitForURL(/\/work-spaces\/\d+(?:\?|$)/)
  const projectId = page.url().match(/work-spaces\/(\d+)/)[1]
  await button('예시 평면도로 시작하기').click()
  await page.getByText('서버에 저장됨').waitFor()
  await page.goto(`${url}/work-spaces/${projectId}/moving-items`)
  await button('보유 가구 가져오기').click()
  await page.getByText('보유 가구 6개를 이삿짐 목록에 추가했어요.').waitFor()

  const base = `/projects/${projectId}/quote-requests`
  const request = (await call('POST', base, { createKey: randomUUID() })).data
  await call('PUT', `${base}/${request.id}`, {
    origin: { postalCode: '06236', address: '서울 강남구 비밀로 152', addressDetail: '1201호', regionCode: 'SEOUL' },
    destination: { postalCode: '13529', address: '경기 성남시 비밀로 166', regionCode: 'GYEONGGI' },
    originCondition: { floor: 12, elevator: true, parking: 'AVAILABLE' },
    destinationCondition: { floor: 3, elevator: false, parking: 'LIMITED' },
    schedule: { moveDate: kstDate(10), preferredTime: 'MORNING' },
    services: { moveType: 'HOME', serviceOptions: ['FULL_PACKING'] },
    attachments: { includeInventory: true, attachLayout: true },
    memo: '피아노 있음',
  })
  const published = await call('POST', `${base}/${request.id}/publish`)
  expect(published.status === 200, `요청 게시 실패: ${published.status} ${published.code}`)
  return { projectId, requestId: request.id }
}

/** 업체 화면에서 견적을 작성해 제출한다. 제출한 견적 ID를 돌려준다. */
export async function submitOffer(partner, url, requestId, { base, detail, conditional }) {
  const { page, button } = partner
  await page.goto(`${url}/partner/console/requests/${requestId}`)
  await page.getByRole('link', { name: '견적 작성하기' }).click()
  await page.getByLabel('기본 비용 (원)').fill(String(base))
  await button('상세 항목 추가').click()
  await page.getByLabel('상세 항목 1 이름').fill('포장')
  await page.getByLabel('상세 항목 1 금액 (원)').fill(String(detail))
  await button('조건부 추가 비용 추가').click()
  await page.getByLabel('조건부 추가 비용 1 이름').fill('사다리차')
  await page.getByLabel('조건부 추가 비용 1 금액 (원)').fill(String(conditional))
  await page.getByLabel('조건부 추가 비용 1 발생 조건').fill('엘리베이터를 쓸 수 없을 때')
  await page.getByLabel('차량 규모').selectOption('TON_5')
  await page.getByLabel('작업 인원 (명)').fill('3')
  await page.getByRole('checkbox', { name: '포장 이사 (요청함)' }).check()
  await page.getByLabel('유효 종료일').fill(kstDate(5))
  await button('견적 확인하기').click()
  await page.getByRole('dialog', { name: '견적 제출 확인' }).getByRole('button', { name: '견적 제출하기' }).click()
  await page.waitForURL(/\/partner\/console\/offers\/\d+$/)
  return Number(page.url().match(/offers\/(\d+)/)[1])
}
