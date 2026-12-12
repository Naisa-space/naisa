// 가구가 많은 워크스페이스에서 한 사람이 가구를 옮길 때 다른 사람 화면에 보이기까지의 시간을 잰다(#47, REQ-NFR-006).
// 사용법: node tools/measure/furniture-collaboration.mjs <화면 주소> <backend 주소> [이동 횟수=30] [받는 쪽 CPU 느리게 배수=1] [가구 수=100]
// backend는 사용자 1, 2가 있는 시험용 서버여야 한다. 실행 방법은 docs/measurements/47-furniture-performance.md에 있다.
import { chromium } from 'playwright'

import {
  createFurniturePage,
  LABEL,
  storeLocalWorkspace,
  waitForLabels,
} from './furniture-plan.mjs'

const [url, backend, presses = '30', rate = '1', count = '100'] = process.argv.slice(2)
const TOTAL = Number(count)
/** 방향키 사이 간격. 앞 이동이 다른 화면에 보인 다음 누르도록 넉넉히 둔다. */
const PRESS_INTERVAL = 400

const browser = await chromium.launch({ channel: 'chrome' })
const errors = []
async function login(userId) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const response = await context.request.get(`${backend}/test/login/${userId}`)
  if (!response.ok()) throw new Error(`로그인 실패: ${response.status()}`)
  const page = await context.newPage()
  page.on('pageerror', (error) => errors.push(`${userId}: ${error.message}`))
  return page
}
const button = (page, name) => page.getByRole('button', { name, exact: true })

// 1. 편집자가 브라우저에 만든 가구 워크스페이스를 서버로 옮겨 공유한다.
const editor = await login(1)
const viewer = await login(2)
await editor.goto(`${url}/work-spaces`)
const localId = await storeLocalWorkspace(
  editor,
  `가구 ${TOTAL}개 협업`,
  createFurniturePage(TOTAL),
)
await editor.goto(`${url}/work-spaces/${localId}`)
await waitForLabels(editor, TOTAL)
await button(editor, '함께 작업').click()
await button(editor, '서버로 옮기기').click()
await editor.waitForURL(/work-spaces\/\d+(?:\?|$)/, { timeout: 60_000 })
const id = editor.url().match(/work-spaces\/(\d+)/)[1]
await editor.getByText('서버에 저장됨').waitFor({ timeout: 30_000 })
await waitForLabels(editor, TOTAL)
await editor.request.get(`${backend}/test/projects/${id}/members/2/EDITOR`)

// 2. 받는 사람은 CPU를 느리게 한 채 같은 워크스페이스를 연다.
const cdp = await viewer.context().newCDPSession(viewer)
await cdp.send('Emulation.setCPUThrottlingRate', { rate: Number(rate) })
await viewer.goto(`${url}/work-spaces/${id}`)
await viewer.getByText('서버에 저장됨').waitFor({ timeout: 90_000 })
await waitForLabels(viewer, TOTAL)
await viewer.waitForTimeout(1000)

// 3. 25번 가구를 방향키로 좌우로 옮기고, 받는 쪽 이름표 위치가 바뀐 시각을 잰다.
const target = `${LABEL}[aria-label^="25 "]`
await editor.locator(target).click()
await editor.evaluate(() => {
  window.pressed = []
  document.addEventListener(
    'keydown',
    (event) => event.key.startsWith('Arrow') && window.pressed.push(Date.now()),
    true,
  )
})
await viewer.evaluate((selector) => {
  window.moved = []
  new MutationObserver(() => window.moved.push(Date.now())).observe(
    document.querySelector(selector),
    {
      attributes: true,
      attributeFilter: ['style'],
    },
  )
}, target)
for (let index = 0; index < Number(presses); index++) {
  await editor.keyboard.press(index % 2 ? 'ArrowLeft' : 'ArrowRight')
  await editor.waitForTimeout(PRESS_INTERVAL)
}
await editor.waitForTimeout(1500)

const pressed = await editor.evaluate(() => window.pressed)
const moved = await viewer.evaluate(() => window.moved)
const delays = pressed
  .map((time) => moved.find((at) => at >= time) - time)
  .filter((delay) => !Number.isNaN(delay))
  .sort((a, b) => a - b)
const at = (ratio) => delays[Math.min(delays.length - 1, Math.floor(delays.length * ratio))]
console.log(
  JSON.stringify(
    {
      chrome: browser.version(),
      furniture: TOTAL,
      viewerCpuRate: Number(rate),
      presses: pressed.length,
      received: delays.length,
      median: at(0.5),
      p95: at(0.95),
      max: delays.at(-1),
      errors,
    },
    null,
    2,
  ),
)
await browser.close()
