import { describe, expect, it } from 'vitest'

import type { ServiceNotification } from '../model/types'
import { groupByDay, notificationKind, relativeTime } from './display'

const now = new Date('2026-12-22T06:00:00Z') // 한국 시간 15:00
const item = (id: number, createdAt: string): ServiceNotification => ({
  id,
  type: 'OFFER_RECEIVED',
  title: '견적 도착',
  body: '',
  target: { screen: 'OFFER', projectId: 1, requestId: 1, offerId: 1, matchId: null },
  read: false,
  createdAt,
})

describe('알림 표시', () => {
  it('종류를 아이콘 묶음으로 나눈다', () => {
    expect(notificationKind('MATCH_COMPLETED')).toBe('good')
    expect(notificationKind('MATCH_CANCELLED')).toBe('bad')
    expect(notificationKind('MOVE_REMINDER')).toBe('reminder')
  })

  it('가까운 시각은 상대 시간으로, 오래된 것은 한국 날짜로 보인다', () => {
    expect(relativeTime('2026-12-22T05:59:40', now)).toBe('방금')
    expect(relativeTime('2026-12-22T05:57:00Z', now)).toBe('3분 전')
    expect(relativeTime('2026-12-22T03:00:00', now)).toBe('3시간 전')
    expect(relativeTime('2026-12-19T03:00:00', now)).toContain('12월 19일')
  })

  it('한국 날짜로 오늘·어제·그 밖으로 묶는다', () => {
    // 2026-12-21T16:00Z는 한국 22일 01:00이라 오늘이다.
    const groups = groupByDay(
      [item(1, '2026-12-22T05:00:00'), item(2, '2026-12-21T16:00:00'), item(3, '2026-12-21T10:00:00'), item(4, '2026-12-18T10:00:00')],
      now,
    )
    expect(groups.map(({ label, items }) => [label, items.map(({ id }) => id)])).toEqual([
      ['오늘', [1, 2]],
      ['어제', [3]],
      [expect.stringContaining('12월 18일'), [4]],
    ])
  })
})
