// 채광 보기를 켜기 전후의 3D FPS를 잰다(#110). 결과는 JSON으로 출력한다.
// 사용법: node tools/measure/sunlight.mjs <화면 주소> <backend 주소> [회차=3] [CPU 느리게 배수=1,4] [가구 수=100]
// backend는 사용자 1이 있는 시험용 서버여야 한다. 실행 방법은 docs/measurements/110-sunlight.md에 있다.
import { chromium } from 'playwright'

import { createFurniturePage, storeLocalWorkspace, waitForLabels } from './furniture-plan.mjs'

const [url, backend, runs = '3', rates = '1,4', count = '100'] = process.argv.slice(2)
const TOTAL = Number(count)
/** 한 동작을 이어서 하는 시간 */
const DURATION = 5000

const round = (value) => Math.round(value * 10) / 10

const browser = await chromium.launch({ channel: 'chrome' })
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
// 프레임마다 WebGL 그리기 호출 수를 센다. 그림자 지도를 다시 그리면 그만큼 늘어난다.
await context.addInitScript(() => {
  window.draws = 0
  const proto = WebGL2RenderingContext.prototype
  for (const name of ['drawElements', 'drawArrays', 'drawElementsInstanced', 'drawArraysInstanced']) {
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
// 햇빛이 들어오도록 방마다 남쪽과 동쪽에 창을 낸다. 남쪽 문(2400~3300mm)과 겹치지 않는다.
for (const room of plan.rooms)
  room.openings.push(
    { type: 'window', wall: 'south', offset: 600, width: 1500 },
    { type: 'window', wall: 'east', offset: 1200, width: 1800 },
  )

async function open() {
  await page.goto(`${url}/work-spaces`)
  const id = await storeLocalWorkspace(page, `채광 ${TOTAL}개`, plan)
  await page.goto(`${url}/work-spaces/${id}`)
  await waitForLabels(page, TOTAL)
  await page.waitForTimeout(500)
}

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

/** 가구가 없는 왼쪽 아래 바닥을 잡고 5초 동안 원을 그리며 시점을 돌린다. */
async function orbit() {
  const canvas = await page.locator('canvas').first().boundingBox()
  const x = canvas.x + 120
  const y = canvas.y + canvas.height - 120
  await page.mouse.move(x, y)
  await page.mouse.down()
  await page.mouse.move(x + 6, y)
  await startProbe()
  const started = Date.now()
  while (Date.now() - started < DURATION) {
    const angle = ((Date.now() - started) / 1000) * Math.PI
    await page.mouse.move(x + Math.cos(angle) * 80, y + Math.sin(angle) * 80)
  }
  const result = await stopProbe()
  await page.mouse.up()
  return result
}

/** 시각 막대를 프레임마다 10분씩 옮긴다. 해가 매 프레임 바뀌는 가장 나쁜 경우다. */
async function scrub() {
  await startProbe()
  await page.evaluate(
    (duration) =>
      new Promise((resolve) => {
        const slider = document.querySelector('input[type="range"][aria-valuetext*=":"]')
        const started = performance.now()
        const step = () => {
          const value = 300 + ((Number(slider.value) - 300 + 10) % 900)
          slider.value = String(value)
          slider.dispatchEvent(new Event('input', { bubbles: true }))
          if (performance.now() - started < duration) requestAnimationFrame(step)
          else resolve()
        }
        requestAnimationFrame(step)
      }),
    DURATION,
  )
  return stopProbe()
}

/** 재생 단추로 하루를 흘려 보낸다(130ms마다 10분). */
async function play() {
  await page.getByRole('slider', { name: '시각' }).fill('300')
  await page.getByRole('button', { name: '하루 흐름 재생' }).click()
  await startProbe()
  await page.waitForTimeout(DURATION)
  const result = await stopProbe()
  await page.getByRole('button', { name: '하루 흐름 멈추기' }).click()
  return result
}

const toggle = () => page.getByRole('button', { name: '채광', exact: true }).click()

const results = []
for (const rate of rates.split(',').map(Number)) {
  for (let run = 1; run <= Number(runs); run++) {
    await cdp.send('Emulation.setCPUThrottlingRate', { rate })
    await open()
    const row = { rate, run }
    // 켜기 전과 켠 뒤를 회차마다 번갈아 잰다.
    if (run % 2) {
      row.off = await orbit()
      await toggle()
      await page.waitForTimeout(300)
      row.on = await orbit()
    } else {
      await toggle()
      await page.waitForTimeout(300)
      row.on = await orbit()
      await toggle()
      await page.waitForTimeout(300)
      row.off = await orbit()
      await toggle()
      await page.waitForTimeout(300)
    }
    row.play = await play()
    row.scrub = await scrub()
    results.push(row)
    console.error(
      `CPU ${rate}배 ${run}회: 끔 ${row.off.fps}fps, 켬 ${row.on.fps}fps, 재생 ${row.play.fps}fps, 막대 끌기 ${row.scrub.fps}fps`,
    )
  }
}
await cdp.send('Emulation.setCPUThrottlingRate', { rate: 1 })
console.log(JSON.stringify({ chrome: browser.version(), furniture: TOTAL, results, errors }, null, 2))
await browser.close()
