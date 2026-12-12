// 가구가 많은 워크스페이스에서 편집할 때의 FPS와 3D 장면을 만드는 시간을 잰다(#47). 결과는 JSON으로 출력한다.
// 사용법: node tools/measure/furniture.mjs <화면 주소> <backend 주소> [회차=3] [CPU 느리게 배수=1,4] [가구 수=100]
// backend는 사용자 1이 있는 시험용 서버여야 한다. 실행 방법은 docs/measurements/47-furniture-performance.md에 있다.
import { chromium } from 'playwright'

import {
  createFurniturePage,
  LABEL,
  storeLocalWorkspace,
  waitForLabels,
} from './furniture-plan.mjs'

const [url, backend, runs = '3', rates = '1,4', count = '100'] = process.argv.slice(2)
const TOTAL = Number(count)
/** 한 동작을 이어서 하는 시간 */
const DURATION = 5000

const round = (value) => Math.round(value * 10) / 10

const browser = await chromium.launch({ channel: 'chrome' })
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
// 프레임마다 WebGL 그리기 호출 수를 센다.
await context.addInitScript(() => {
  window.draws = 0
  const proto = WebGL2RenderingContext.prototype
  for (const name of [
    'drawElements',
    'drawArrays',
    'drawElementsInstanced',
    'drawArraysInstanced',
  ]) {
    const original = proto[name]
    proto[name] = function (...args) {
      window.draws++
      return original.apply(this, args)
    }
  }
})
const login = await context.request.get(`${backend}/test/login/1`)
if (!login.ok()) throw new Error(`로그인 실패: ${login.status()}`)
const page = await context.newPage()
const errors = []
page.on('pageerror', (error) => errors.push(error.message))
const cdp = await context.newCDPSession(page)
const plan = createFurniturePage(TOTAL)

/** 처음 열면 3D다. 가구 이름표가 모두 나올 때까지를 연 시간으로 본다. */
async function open() {
  await page.goto(`${url}/work-spaces`)
  const id = await storeLocalWorkspace(page, `가구 ${TOTAL}개`, plan)
  const started = Date.now()
  await page.goto(`${url}/work-spaces/${id}`)
  await waitForLabels(page, TOTAL)
  const ms = Date.now() - started
  await page.waitForTimeout(500)
  return ms
}

/** 동작하는 동안의 프레임 간격, 50ms가 넘는 작업, 그리기 호출 수 */
async function startProbe() {
  await page.evaluate(() => {
    window.probe = { frames: [], long: [], draws: window.draws, running: true }
    const tick = (time) => {
      if (!window.probe.running) return
      window.probe.frames.push(time)
      requestAnimationFrame(tick)
    }
    requestAnimationFrame(tick)
    window.probe.observer = new PerformanceObserver((list) => {
      for (const entry of list.getEntries()) window.probe.long.push(entry.duration)
    })
    window.probe.observer.observe({ type: 'longtask' })
  })
}
async function stopProbe() {
  const result = await page.evaluate(() => {
    const { frames, long, draws, observer } = window.probe
    window.probe.running = false
    observer.disconnect()
    const gaps = frames
      .slice(1)
      .map((time, index) => time - frames[index])
      .sort((a, b) => a - b)
    const at = (ratio) => gaps[Math.min(gaps.length - 1, Math.floor(gaps.length * ratio))]
    return {
      fps: (frames.length - 1) / ((frames.at(-1) - frames[0]) / 1000),
      p95: at(0.95),
      longTasks: long.length,
      drawsPerFrame: (window.draws - draws) / Math.max(1, frames.length - 1),
    }
  })
  return {
    fps: round(result.fps),
    p95: round(result.p95),
    longTasks: result.longTasks,
    drawsPerFrame: Math.round(result.drawsPerFrame),
  }
}

/** 누른 채 원을 그리며 움직인다. 앞 이벤트를 처리하는 대로 다음 이벤트를 보낸다. */
async function circle(x, y, radius) {
  await page.mouse.move(x, y)
  await page.mouse.down()
  await page.mouse.move(x + 6, y)
  await startProbe()
  const started = Date.now()
  while (Date.now() - started < DURATION) {
    const angle = ((Date.now() - started) / 1000) * Math.PI
    await page.mouse.move(x + Math.cos(angle) * radius, y + Math.sin(angle) * radius)
  }
  const result = await stopProbe()
  await page.mouse.up()
  return result
}

/** 가구가 없는 왼쪽 아래 바닥을 잡고 시점을 돌린다. */
async function orbit3d() {
  const canvas = await page.locator('canvas').first().boundingBox()
  return circle(canvas.x + 120, canvas.y + canvas.height - 120, 80)
}

/** 3D에서 가구를 하나 더 놓고 이름표가 늘어 화면에 그려질 때까지 */
async function add3d() {
  const started = Date.now()
  await page.locator('button', { hasText: '3인용 소파' }).first().click()
  await waitForLabels(page, TOTAL + 1)
  return Date.now() - started
}

const stored = () =>
  page.evaluate(
    () => JSON.parse(localStorage.getItem('naisa:workspaces:v1'))[0].pages[0].furniture[24],
  )
/** 25번 침대를 끈다. 이름표 아래를 눌러 보고 실제로 선택되는 자리를 잡는다. */
async function drag3d() {
  const label = page.locator(`${LABEL}[aria-label^="25 "]`)
  const box = await label.boundingBox()
  const x = box.x + box.width / 2
  let y
  for (const below of [20, 30, 45, 60, 80, 100]) {
    await page.mouse.click(x, box.y + box.height / 2 + below)
    if (await label.evaluate((element) => element.className.includes('bg-evergreen'))) {
      y = box.y + box.height / 2 + below
      break
    }
  }
  if (y === undefined) throw new Error('3D에서 25번 가구를 잡지 못했습니다.')
  const before = await stored()
  const result = await circle(x, y, 50)
  await page.waitForTimeout(700)
  const after = await stored()
  if (before.x === after.x && before.z === after.z)
    throw new Error('3D에서 끈 가구가 움직이지 않았습니다.')
  return result
}

async function drag2d() {
  await page
    .getByRole('radio', { name: '2D', exact: true })
    .or(page.getByRole('button', { name: '2D', exact: true }))
    .first()
    .click()
  await page.waitForTimeout(300)
  const piece = await page
    .locator('svg[aria-label="2D 평면도"] g.cursor-move')
    .nth(40)
    .boundingBox()
  return circle(piece.x + piece.width / 2, piece.y + piece.height / 2, 60)
}

const results = []
for (const rate of rates.split(',').map(Number)) {
  for (let run = 1; run <= Number(runs); run++) {
    await cdp.send('Emulation.setCPUThrottlingRate', { rate })
    const row = { rate, run }
    row.open3dMs = await open()
    row.orbit3d = await orbit3d()
    row.add3dMs = await add3d()
    row.drag3d = await drag3d()
    row.drag2d = await drag2d()
    results.push(row)
    console.error(
      `CPU ${rate}배 ${run}회: 열기 ${row.open3dMs}ms, 회전 ${row.orbit3d.fps}fps, 추가 ${row.add3dMs}ms, 3D 끌기 ${row.drag3d.fps}fps, 2D 끌기 ${row.drag2d.fps}fps`,
    )
  }
}
await cdp.send('Emulation.setCPUThrottlingRate', { rate: 1 })
console.log(
  JSON.stringify({ chrome: browser.version(), furniture: TOTAL, results, errors }, null, 2),
)
await browser.close()
