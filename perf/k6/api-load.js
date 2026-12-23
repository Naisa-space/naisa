// 운영 API 부하 테스트(#177). 사용 방법은 docs/18_SERVICE_METRICS.md에 있다.
// 방문 기록 API(/api/visits)는 부르지 않아 실제 방문자 통계에 섞이지 않는다.
import http from 'k6/http'
import { check, sleep } from 'k6'

const BASE = __ENV.BASE_URL || 'https://naisa-app.duckdns.org'
const OUT = __ENV.OUT_DIR || '.'
// 단계별 가상 사용자 수. 예) STEPS=50,100,200,400,600,800,1000
// 로그인 토큰이 3분이면 만료되므로 단계는 7개(20초씩, 2분 30초) 이내로 둔다.
const steps = (__ENV.STEPS || '10,25,50,100,150,200').split(',').map(Number)
if (steps.length > 7) throw new Error('단계는 7개 이내로 둔다(토큰 3분 만료).')
export const options = {
  scenarios: {
    ramp: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [...steps.map((target) => ({ duration: '20s', target })), { duration: '10s', target: 0 }],
      gracefulRampDown: '5s',
    },
  },
  thresholds: {
    // 서버가 버티지 못하면 바로 멈춘다(운영 서버 보호).
    http_req_failed: [{ threshold: 'rate<0.05', abortOnFail: true, delayAbortEval: '10s' }],
    http_req_duration: [{ threshold: 'p(95)<3000', abortOnFail: true, delayAbortEval: '10s' }],
    'http_req_duration{name:csrf}': ['p(95)<1000'],
    'http_req_duration{name:me}': ['p(95)<1000'],
    'http_req_duration{name:projects}': ['p(95)<1000'],
    'http_req_duration{name:mibt-image}': ['p(95)<1000'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
}

/** 시작 전에 한 번 로그인해 모든 가상 사용자가 같은 토큰을 쓴다(BCrypt 로그인을 반복하지 않는다). */
export function setup() {
  const loginId = __ENV.LOADTEST_ID
  const password = __ENV.LOADTEST_PASSWORD
  if (!loginId || !password) throw new Error('LOADTEST_ID와 LOADTEST_PASSWORD를 설정하세요.')
  const csrf = http.get(`${BASE}/api/auth/csrf`).json('data.token')
  const login = http.post(`${BASE}/api/auth/login`, JSON.stringify({ loginId, password }), {
    headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrf },
  })
  if (login.status !== 200) throw new Error(`로그인 실패: ${login.status}`)
  return { token: login.json('data.accessToken') }
}

const images = Array.from({ length: 12 }, (_, i) => `/mibt/images/v2/M${String(i + 1).padStart(2, '0')}.webp`)

export default function (data) {
  const auth = { headers: { Authorization: `Bearer ${data.token}` } }
  const pick = Math.random()
  let res
  if (pick < 0.3) res = http.get(`${BASE}/api/auth/csrf`, { tags: { name: 'csrf' } })
  else if (pick < 0.6) res = http.get(`${BASE}/api/users/me`, { ...auth, tags: { name: 'me' } })
  else if (pick < 0.85) res = http.get(`${BASE}/api/projects`, { ...auth, tags: { name: 'projects' } })
  else res = http.get(`${BASE}${images[Math.floor(Math.random() * images.length)]}`, { tags: { name: 'mibt-image' } })
  check(res, { 'status 200': (r) => r.status === 200 })
  sleep(1)
}

function ms(metric, stat) {
  const value = metric?.values?.[stat]
  return value == null ? '-' : value.toFixed(1)
}

export function handleSummary(data) {
  const m = data.metrics
  const rows = ['csrf', 'me', 'projects', 'mibt-image'].map((name) => {
    const metric = m[`http_req_duration{name:${name}}`]
    return `| ${name} | ${ms(metric, 'med')} | ${ms(metric, 'p(95)')} | ${ms(metric, 'p(99)')} | ${ms(metric, 'max')} |`
  })
  const failed = (m.http_req_failed?.values?.rate ?? 0) * 100
  const md = [
    `# 부하 테스트 결과`,
    '',
    `- 대상: ${BASE}`,
    `- 시각: ${new Date().toISOString()}`,
    `- 최대 가상 사용자: ${m.vus_max?.values?.max ?? '-'}명 (단계 ${steps.join(' → ')}, 20초씩, 요청 사이 1초 쉼)`,
    `- 총 요청: ${m.http_reqs?.values?.count ?? 0}건, 초당 평균 ${(m.http_reqs?.values?.rate ?? 0).toFixed(1)}건`,
    `- 실패율: ${failed.toFixed(2)}%`,
    `- 전체 응답 시간(ms): 중앙값 ${ms(m.http_req_duration, 'med')}, p95 ${ms(m.http_req_duration, 'p(95)')}, p99 ${ms(m.http_req_duration, 'p(99)')}, 최대 ${ms(m.http_req_duration, 'max')}`,
    `- 기준 통과: ${Object.entries(data.metrics).every(([, v]) => !v.thresholds || Object.values(v.thresholds).every((t) => t.ok)) ? '예' : '아니오'}`,
    '',
    '| 요청 | 중앙값(ms) | p95 | p99 | 최대 |',
    '| --- | ---: | ---: | ---: | ---: |',
    ...rows,
    '',
  ].join('\n')
  return {
    [`${OUT}/summary.json`]: JSON.stringify(data, null, 2),
    [`${OUT}/summary.md`]: md,
    stdout: md,
  }
}
