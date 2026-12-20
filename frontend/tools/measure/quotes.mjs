// 업체 견적 요청 목록과 사용자 수신 견적 목록·비교의 응답 시간과 쿼리 수를 MySQL 8.4에서 잰다.
// 준비: 빈 MySQL을 쓰는 테스트 프로필 backend를 켜고 fixtures/quotes.sql을 넣는다(docs/measurements/partner-quote-stabilization.md).
// 사용법: node tools/measure/quotes.mjs <backend 주소> <MySQL 컨테이너> [반복 횟수]
import { execFileSync } from 'node:child_process'

import { request } from 'playwright'

const [backend = 'http://127.0.0.1:8080', container = 'naisa-measure', rounds = '100'] = process.argv.slice(2)
const repeats = Number(rounds)
const round = (value) => Math.round(value * 10) / 10
function summarize(values) {
  const sorted = [...values].sort((left, right) => left - right)
  const at = (ratio) => round(sorted[Math.ceil(sorted.length * ratio) - 1])
  return { median: at(0.5), p95: at(0.95), max: at(1) }
}
/** 서버 전체가 실행한 SELECT 수. 주기 작업이 섞이므로 여러 번 재서 가장 작은 차이를 쓴다. */
const selects = () => Number(execFileSync('docker', ['exec', container, 'mysql', '-uroot', '-pmeasure', '-N', '-e',
  "SHOW GLOBAL STATUS LIKE 'Com_select'"], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim().split('\t')[1])

async function session(userId) {
  const context = await request.newContext({ baseURL: backend })
  const login = await context.get(`/test/login/${userId}`)
  if (!login.ok()) throw new Error(`테스트 로그인 실패: ${login.status()}`)
  const { accessToken } = await login.json()
  return async (path) => {
    const started = performance.now()
    const response = await context.get(`/api${path}`, { headers: { Authorization: `Bearer ${accessToken}` } })
    const body = await response.text()
    const elapsed = performance.now() - started
    if (!response.ok()) throw new Error(`${path}: ${response.status()} ${body.slice(0, 200)}`)
    return { elapsed, bytes: Buffer.byteLength(body), data: JSON.parse(body).data }
  }
}

const owner = await session(1)
const partner = await session(2)
const many = (await owner('/projects/1/quote-requests/1/offers')).data.offers
const few = (await owner('/projects/2/quote-requests/2/offers')).data.offers
const compare = (project, offers) => `/projects/${project}/quote-requests/${project}/offers/compare?offerIds=`
  + offers.slice(0, 4).map(({ id }) => id).join('&offerIds=')
const cases = {
  '업체 요청 목록 첫 페이지(20건)': () => partner('/partner/quote-requests?page=0&size=20'),
  '업체 요청 목록 100번째 페이지(20건)': () => partner('/partner/quote-requests?page=99&size=20'),
  '업체 요청 목록 출발지 필터': () => partner('/partner/quote-requests?page=0&size=20&fromRegion=SEOUL'),
  '내 견적 목록(20건)': () => partner('/partner/quote-offers?page=0&size=20'),
  '내 견적 목록 유효만(20건)': () => partner('/partner/quote-offers?state=VALID&page=0&size=20'),
  '받은 견적 목록 5건': () => owner('/projects/2/quote-requests/2/offers'),
  '받은 견적 목록 100건': () => owner('/projects/1/quote-requests/1/offers'),
  '견적 4건 비교(요청의 견적 5건)': () => owner(compare(2, few)),
  '견적 4건 비교(요청의 견적 100건)': () => owner(compare(1, many)),
}

const result = {}
for (const [name, run] of Object.entries(cases)) {
  for (let index = 0; index < 20; index += 1) await run()
  const deltas = []
  for (let index = 0; index < 5; index += 1) {
    const before = selects()
    await run()
    deltas.push(selects() - before)
  }
  const samples = []
  for (let index = 0; index < repeats; index += 1) samples.push(await run())
  const { data } = samples[0]
  result[name] = { latencyMs: summarize(samples.map(({ elapsed }) => elapsed)), selects: Math.min(...deltas),
    bytes: samples[0].bytes, rows: data.content?.length ?? data.offers?.length ?? data.length, total: data.totalElements }
}
console.log(JSON.stringify({ rounds: repeats, result }, null, 2))
process.exit(0)
