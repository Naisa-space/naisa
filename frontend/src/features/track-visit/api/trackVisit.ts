import { apiClient, getCsrfToken } from '@/shared/api'

const VISITOR_KEY = 'naisa.visitorId'
const SENT_KEY = 'naisa.visitSent'
const UUID_PATTERN = /^[0-9a-f]{8}-([0-9a-f]{4}-){3}[0-9a-f]{12}$/i

/** 한국 날짜(YYYY-MM-DD). 서버 집계 날짜와 같다. */
export function koreanDate(now: Date = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul' }).format(now)
}

function visitorId(): string {
  const saved = localStorage.getItem(VISITOR_KEY)
  if (saved && UUID_PATTERN.test(saved)) return saved
  const created = crypto.randomUUID()
  localStorage.setItem(VISITOR_KEY, created)
  return created
}

/**
 * 방문자 통계(#177)에 오늘 방문을 알린다. 같은 날 같은 사람(익명 또는 회원)은 한 번만 보낸다.
 * 화면에 보이지 않는 통계라 실패해도 알리지 않고, 다음에 다시 보낸다.
 *
 * @param who 로그인했으면 `user:<id>`, 아니면 `anon`. 로그인 전후는 서버도 다른 방문자로 센다.
 */
export async function trackVisit(who: string, now: Date = new Date()): Promise<void> {
  try {
    const marker = `${koreanDate(now)}|${who}`
    if (localStorage.getItem(SENT_KEY) === marker) return
    await apiClient.post('/visits', { visitorId: visitorId() }, {
      headers: { 'X-XSRF-TOKEN': await getCsrfToken() },
    })
    localStorage.setItem(SENT_KEY, marker)
  } catch {
    // 통계는 화면 동작과 무관하다.
  }
}
