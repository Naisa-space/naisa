// 프로젝트 목록·상세와 워크스페이스 초기 WebSocket 조회를 같은 조건으로 반복 측정한다.
// 사용법: node tools/measure/api.mjs <backend 주소> [프로젝트 수] [반복 횟수] [동시 요청 수]
import { request } from 'playwright'
import WebSocket from 'ws'

const [backend = 'http://127.0.0.1:8080', projectCount = '100', rounds = '50', concurrency = '10'] = process.argv.slice(2)
const count = Number(projectCount)
const repeats = Number(rounds)
const parallel = Number(concurrency)
const context = await request.newContext({ baseURL: backend })

const round = (value) => Math.round(value * 10) / 10
function summarize(values) {
  const sorted = [...values].sort((left, right) => left - right)
  const at = (ratio) => round(sorted[Math.ceil(sorted.length * ratio) - 1])
  return { count: sorted.length, median: at(0.5), p95: at(0.95), max: at(1) }
}

const login = await context.get('/test/login/1')
if (!login.ok()) throw new Error(`테스트 로그인 실패: ${login.status()}`)
const { accessToken } = await login.json()
const csrf = await context.get('/api/auth/csrf')
const csrfToken = (await csrf.json()).data.token
const headers = { Authorization: `Bearer ${accessToken}`, 'X-XSRF-TOKEN': csrfToken }

const projects = []
for (let index = 0; index < count; index += parallel) {
  const batch = Array.from({ length: Math.min(parallel, count - index) }, async (_, offset) => {
    const response = await context.post('/api/projects', {
      headers,
      data: {
        name: `성능 측정 ${index + offset + 1}`,
        moveDate: null,
        address: null,
        createKey: crypto.randomUUID(),
      },
    })
    if (!response.ok()) throw new Error(`프로젝트 생성 실패: ${response.status()}`)
    return (await response.json()).data
  })
  projects.push(...await Promise.all(batch))
}

async function timed(run) {
  const started = performance.now()
  const response = await run()
  const elapsed = performance.now() - started
  if (!response.ok()) throw new Error(`측정 요청 실패: ${response.status()}`)
  return { elapsed, bytes: Buffer.byteLength(await response.text()) }
}

// JIT·커넥션 풀 워밍업은 결과에서 뺀다.
for (let index = 0; index < 10; index += 1) {
  await context.get('/api/projects?page=0&size=100', { headers })
  await context.get(`/api/projects/${projects[0].id}`, { headers })
}

const list = []
const detail = []
for (let index = 0; index < repeats; index += 1) {
  list.push(await timed(() => context.get('/api/projects?page=0&size=100', { headers })))
  detail.push(await timed(() => context.get(`/api/projects/${projects[index % projects.length].id}`, { headers })))
}

const concurrent = []
for (let index = 0; index < repeats; index += parallel) {
  concurrent.push(...await Promise.all(
    Array.from({ length: Math.min(parallel, repeats - index) }, () =>
      timed(() => context.get('/api/projects?page=0&size=100', { headers }))),
  ))
}

const socketUrl = `${backend.replace(/^http/, 'ws')}/api/workspaces/${projects[0].workspaceId}/socket`
async function openWorkspace() {
  const started = performance.now()
  return new Promise((resolve, reject) => {
    const socket = new WebSocket(socketUrl, ['naisa', `naisa.jwt.${accessToken}`], {
      headers: { Origin: 'http://localhost:4173' },
      perMessageDeflate: false,
    })
    socket.on('error', reject)
    socket.on('message', (data) => {
      const message = JSON.parse(data)
      if (message.type !== 'init') return
      const result = { elapsed: performance.now() - started, bytes: Buffer.byteLength(data) }
      socket.close()
      resolve(result)
    })
  })
}

await openWorkspace()
const workspace = []
for (let index = 0; index < repeats; index += 1) workspace.push(await openWorkspace())

const result = (values) => ({
  latencyMs: summarize(values.map(({ elapsed }) => elapsed)),
  responseBytes: summarize(values.map(({ bytes }) => bytes)),
})
console.log(JSON.stringify({
  conditions: { projectCount: count, rounds: repeats, concurrency: parallel, database: 'H2 memory' },
  projectList: result(list),
  projectDetail: result(detail),
  projectListConcurrent: result(concurrent),
  workspaceInit: result(workspace),
}, null, 2))

await context.dispose()
