// 공동 편집이 다른 사람에게 보일 때까지의 시간과 여러 명이 함께 고칠 때의 전달 시간을 잰다. 결과는 JSON으로 출력한다.
// 사용법: node tools/measure/collaboration.mjs <화면 주소> <backend 주소> [반복 횟수]
// backend는 사용자 1, 2가 있는 시험용 서버여야 한다. 실행 방법은 docs/measurements/26-workspace-collaboration.md에 있다.
import { chromium } from 'playwright'

const [url, backend, rounds = '50'] = process.argv.slice(2)
const CONNECTIONS = [2, 10, 30]
const EDIT_INTERVAL = 200
const EDITS_PER_CONNECTION = 50

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))
const bytes = (value) =>
  Buffer.byteLength(typeof value === 'string' ? value : JSON.stringify(value))
const round = (value) => Math.round(value * 10) / 10
function summarize(values) {
  const sorted = [...values].sort((a, b) => a - b)
  const at = (ratio) => round(sorted[Math.ceil(sorted.length * ratio) - 1])
  return { count: sorted.length, median: at(0.5), p95: at(0.95), max: at(1) }
}

const browser = await chromium.launch({ channel: 'chrome' })
async function login(userId) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const response = await context.request.get(`${backend}/test/login/${userId}`)
  if (!response.ok()) throw new Error(`로그인 실패: ${response.status()}`)
  // 화면이 편집을 보내고 받은 시각을 남긴다.
  await context.addInitScript(() => {
    const now = () => performance.timeOrigin + performance.now()
    const isEdit = (data) => typeof data === 'string' && data.startsWith('{"type":"edit"')
    window.marks = {}
    addEventListener('click', () => (window.marks.clicked = now()), true)
    window.WebSocket = class extends WebSocket {
      constructor(...args) {
        super(...args)
        this.addEventListener('message', ({ data }) => {
          if (isEdit(data)) window.marks.received = now()
        })
      }
      send(data) {
        if (isEdit(data)) window.marks.sent = now()
        super.send(data)
      }
    }
  })
  return context.newPage()
}
const button = (page, name) => page.getByRole('button', { name, exact: true })

// 1. 두 브라우저: 한 사람이 누른 때부터 다른 사람 화면의 DOM이 바뀔 때까지
const editor = await login(1)
const viewer = await login(2)
await editor.goto(`${url}/work-spaces/new`)
await button(editor, '예시 평면도로 시작하기').click()
await button(editor, '함께 작업').click()
await editor.getByLabel('이사 예정일').fill('2027-01-10')
await button(editor, '서버로 옮기기').click()
// 옮기기 전의 UUID도 숫자로 시작할 수 있다.
const SHARED_URL = /work-spaces\/(\d+)(?:\?|$)/
await editor.waitForURL(SHARED_URL)
const id = editor.url().match(SHARED_URL)[1]
await editor.request.get(`${backend}/test/projects/${id}/members/2/EDITOR`)

const frames = []
viewer.on('websocket', (socket) =>
  socket.on('framereceived', ({ payload }) => frames.push(JSON.parse(payload))),
)
await viewer.goto(`${url}/work-spaces/${id}`)
const swatch = '[aria-current=page] [title^="벽지"]'
await viewer.locator(swatch).waitFor()
await editor.getByText('서버에 저장됨').waitFor()

const steps = { clickToSend: [], sendToReceive: [], receiveToShow: [], total: [] }
for (let index = 0; index < Number(rounds); index += 1) {
  const name = index % 2 ? '샌드' : '스카이'
  const shown = viewer.evaluate(
    ([selector, title]) =>
      new Promise((resolve) => {
        const check = () => {
          if (document.querySelector(selector)?.getAttribute('title') !== title) return
          observer.disconnect()
          resolve(performance.timeOrigin + performance.now())
        }
        const observer = new MutationObserver(check)
        observer.observe(document.body, { subtree: true, childList: true, attributes: true })
      }),
    [swatch, `벽지 ${name}`],
  )
  await viewer.evaluate(() => undefined)
  await button(editor, name).click()
  const shownAt = await shown
  const { clicked, sent } = await editor.evaluate(() => window.marks)
  const { received } = await viewer.evaluate(() => window.marks)
  steps.clickToSend.push(sent - clicked)
  steps.sendToReceive.push(received - sent)
  steps.receiveToShow.push(shownAt - received)
  steps.total.push(shownAt - clicked)
  await sleep(200)
}
const init = frames.find(({ type }) => type === 'init')
const edits = frames.filter(({ type }) => type === 'edit')
const size = {
  furniture: init.pages.flatMap(({ furniture }) => furniture).length,
  documentBytes: bytes(init.pages),
  editBytes: summarize(edits.map(bytes)).median,
}

// 2. 여러 연결: 모두가 가구를 계속 옮길 때 보낸 때부터 다른 연결이 받을 때까지
const cookie = (await editor.context().cookies(backend))
  .map(({ name, value }) => `${name}=${value}`)
  .join('; ')
const chrome = browser.version()
await browser.close()

const [page] = init.pages
const socketUrl = `${url.replace(/^http/, 'ws')}/api/workspaces/${id}/socket`
/** 받은 편집을 순서대로 반영해 가구의 위치를 들고 있는 연결 */
function connect(onEdit) {
  return new Promise((resolve, reject) => {
    const socket = new WebSocket(socketUrl, { headers: { cookie, origin: url } })
    const client = { socket, received: 0, positions: new Map(), closed: false }
    socket.onerror = () => reject(new Error('연결 실패'))
    socket.onclose = ({ code }) => {
      client.closed = true
      // 전체 상태를 받기 전에 닫힌 경우. 받은 뒤라면 아무 일도 없다.
      reject(new Error(`연결이 닫힘(${code})`))
    }
    socket.onmessage = ({ data }) => {
      const now = performance.now()
      const message = JSON.parse(data)
      if (message.type === 'init') {
        for (const { id, x, z } of message.pages[0].furniture) client.positions.set(id, { x, z })
        resolve(client)
      } else if (message.type === 'edit') {
        client.received += 1
        for (const { id, value } of message.operations)
          client.positions.set(id, { ...client.positions.get(id), ...value })
        onEdit?.(client, message.eventId, now)
      }
    }
  })
}

const load = []
for (const count of CONNECTIONS) {
  const sentAt = new Map()
  const times = []
  const clients = []
  for (let index = 0; index < count; index += 1) {
    clients.push(
      await connect((client, eventId, now) => {
        const sent = sentAt.get(eventId)
        if (sent.client !== client) times.push(now - sent.at)
      }),
    )
  }
  const started = performance.now()
  await Promise.all(
    clients.map(async (client, index) => {
      await sleep((index / count) * EDIT_INTERVAL)
      for (let edit = 0; edit < EDITS_PER_CONNECTION; edit += 1) {
        // 여러 연결이 같은 가구를 고르므로 같은 속성을 동시에 고치는 경우도 생긴다.
        const target = page.furniture[(index + edit) % page.furniture.length]
        const value = {
          x: Math.round(Math.random() * 4000),
          ...(edit % 2 && { z: Math.round(Math.random() * 3000) }),
        }
        const eventId = crypto.randomUUID()
        const operation = {
          type: 'set',
          target: 'furniture',
          pageId: page.id,
          id: target.id,
          value,
        }
        sentAt.set(eventId, { client, at: performance.now() })
        client.socket.send(JSON.stringify({ type: 'edit', eventId, operations: [operation] }))
        await sleep(EDIT_INTERVAL)
      }
    }),
  )
  const seconds = (performance.now() - started) / 1000
  const total = count * EDITS_PER_CONNECTION
  const deadline = performance.now() + 30_000
  while (clients.some(({ received }) => received < total) && performance.now() < deadline)
    await sleep(50)
  const fresh = await connect()
  const state = ({ positions }) =>
    JSON.stringify(
      [...positions].sort(([a], [b]) => (a < b ? -1 : 1)).map(([id, { x, z }]) => [id, x, z]),
    )
  load.push({
    connections: count,
    editsPerSecond: round(total / seconds),
    sent: total,
    missing: clients.reduce((sum, { received }) => sum + total - received, 0),
    disconnected: clients.filter(({ closed }) => closed).length,
    sameAsServer: clients.filter((client) => state(client) === state(fresh)).length,
    deliveryMs: summarize(times),
  })
  for (const { socket } of [...clients, fresh]) socket.close()
  await sleep(500)
}

const screenMs = Object.fromEntries(
  Object.entries(steps).map(([name, values]) => [name, summarize(values)]),
)
console.log(JSON.stringify({ chrome, screenMs, size, load }, null, 2))
