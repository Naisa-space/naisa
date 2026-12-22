import type { NotificationType, ServiceNotification } from '../model/types'

/** 알림 종류를 아이콘 묶음으로 나눈다. 화면은 이 값으로 아이콘과 색을 고른다. */
export type NotificationKind = 'quote' | 'offer' | 'match' | 'good' | 'bad' | 'reminder'

const KIND: Record<NotificationType, NotificationKind> = {
  QUOTE_REQUEST_RECEIVED: 'quote',
  QUOTE_REQUEST_CLOSED: 'quote',
  OFFER_RECEIVED: 'offer',
  OFFER_EXPIRED: 'bad',
  MATCH_REQUESTED: 'match',
  MATCH_ACCEPTED: 'good',
  MATCH_REJECTED: 'bad',
  MATCH_CANCEL_REQUESTED: 'bad',
  MATCH_CANCEL_REJECTED: 'match',
  MATCH_CANCELLED: 'bad',
  MATCH_EXPIRED: 'bad',
  MATCH_STARTED: 'match',
  MATCH_COMPLETED: 'good',
  MOVE_REMINDER: 'reminder',
}

export const KIND_LABEL: Record<NotificationKind, string> = {
  quote: '견적 요청',
  offer: '견적',
  match: '매칭',
  good: '완료',
  bad: '취소·만료',
  reminder: '이사 알림',
}

export const notificationKind = (type: NotificationType): NotificationKind => KIND[type] ?? 'match'

/** 서버 시각(UTC, 시간대 표시가 없을 수 있음)을 Date로 읽는다. */
export function parseUtc(utc: string): Date {
  return new Date(/[zZ]|[+-]\d\d:\d\d$/.test(utc) ? utc : `${utc}Z`)
}

const SEOUL = 'Asia/Seoul'
const dayKey = (date: Date) =>
  new Intl.DateTimeFormat('en-CA', { timeZone: SEOUL, year: 'numeric', month: '2-digit', day: '2-digit' }).format(date)

/** "방금", "3분 전", "2시간 전", 그보다 오래면 한국 시간 "오후 3:20" 또는 "12월 20일". */
export function relativeTime(utc: string, now: Date = new Date()): string {
  const date = parseUtc(utc)
  if (Number.isNaN(date.getTime())) return utc
  const minutes = Math.floor((now.getTime() - date.getTime()) / 60_000)
  if (minutes < 1) return '방금'
  if (minutes < 60) return `${minutes}분 전`
  if (minutes < 60 * 6) return `${Math.floor(minutes / 60)}시간 전`
  if (dayKey(date) === dayKey(now))
    return date.toLocaleTimeString('ko-KR', { timeZone: SEOUL, hour: 'numeric', minute: '2-digit' })
  return date.toLocaleDateString('ko-KR', { timeZone: SEOUL, month: 'long', day: 'numeric' })
}

/** 한국 날짜로 묶는다. 이름은 오늘·어제, 그 밖에는 "12월 20일 (일)". 목록 순서는 유지한다. */
export function groupByDay(
  items: ServiceNotification[],
  now: Date = new Date(),
): { key: string; label: string; items: ServiceNotification[] }[] {
  const today = dayKey(now)
  const yesterday = dayKey(new Date(now.getTime() - 86_400_000))
  const groups: { key: string; label: string; items: ServiceNotification[] }[] = []
  for (const item of items) {
    const date = parseUtc(item.createdAt)
    const key = Number.isNaN(date.getTime()) ? 'unknown' : dayKey(date)
    let group = groups.at(-1)
    if (!group || group.key !== key) {
      const label =
        key === today
          ? '오늘'
          : key === yesterday
            ? '어제'
            : key === 'unknown'
              ? '날짜 없음'
              : date.toLocaleDateString('ko-KR', { timeZone: SEOUL, month: 'long', day: 'numeric', weekday: 'short' })
      group = { key, label, items: [] }
      groups.push(group)
    }
    group.items.push(item)
  }
  return groups
}
