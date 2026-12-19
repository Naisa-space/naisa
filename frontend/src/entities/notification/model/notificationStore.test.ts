import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { ApiClientError } from '@/shared/api'

import * as api from '../api/notificationApi'
import { useNotificationStore } from './notificationStore'
import type { ServiceNotification } from './types'

vi.mock('../api/notificationApi')

const item = (id: number, read = false): ServiceNotification => ({
  id, read, type: 'OFFER_RECEIVED', title: '새 견적', body: '본문', createdAt: '2026-12-20T00:00:00',
  target: { screen: 'OFFER', projectId: 1, requestId: 2, offerId: id, matchId: null },
})
const ids = (items: ServiceNotification[]) => items.map(({ id }) => id)

beforeEach(() => {
  vi.resetAllMocks()
  setActivePinia(createPinia())
})

describe('알림 저장소', () => {
  it('이어서 읽은 알림을 ID로 합친다', async () => {
    const store = useNotificationStore()
    vi.mocked(api.fetchNotifications)
      .mockResolvedValueOnce({ content: [item(5), item(4)], nextBefore: 4 })
      .mockResolvedValueOnce({ content: [item(4), item(3)], nextBefore: null })
    await store.load()
    await store.load(true)
    expect(api.fetchNotifications).toHaveBeenLastCalledWith({ unreadOnly: false, before: 4, size: 20 })
    expect(ids(store.items)).toEqual([5, 4, 3])
    expect(store.nextBefore).toBeNull()
  })

  it('서버가 받아들인 알림만 읽음으로 바꾼다', async () => {
    const store = useNotificationStore()
    vi.mocked(api.fetchNotifications).mockResolvedValue({ content: [item(2), item(1)], nextBefore: null })
    await store.load()
    vi.mocked(api.readNotification).mockRejectedValueOnce(new ApiClientError('NOTIFICATION_404', '없음', 404))
    await expect(store.read(2)).rejects.toThrow()
    expect(store.items[0]?.read).toBe(false)
    await store.readAll()
    expect(api.readNotificationsUpTo).toHaveBeenCalledWith(2)
    expect(store.items.every(({ read }) => read)).toBe(true)
  })

  it('실시간으로 같은 알림을 여러 번 받아도 하나만 남기고 최근 순으로 둔다', async () => {
    const store = useNotificationStore()
    store.receive(item(1))
    expect(store.items).toEqual([])
    vi.mocked(api.fetchNotifications).mockResolvedValue({ content: [item(3), item(1)], nextBefore: null })
    await store.load()
    store.receive(item(4))
    store.receive(item(4))
    store.receive(item(2))
    expect(ids(store.items)).toEqual([4, 3, 2, 1])
    expect(api.fetchUnreadCount).toHaveBeenCalledTimes(4)
  })

  it('다시 연결하면 놓친 알림을 채우고 이어 읽은 목록을 지킨다', async () => {
    const store = useNotificationStore()
    vi.mocked(api.fetchNotifications)
      .mockResolvedValueOnce({ content: [item(5), item(4)], nextBefore: 4 })
      .mockResolvedValueOnce({ content: [item(3)], nextBefore: 3 })
      .mockResolvedValueOnce({ content: [item(6), item(5, true)], nextBefore: 5 })
      .mockResolvedValueOnce({ content: [item(30), item(29)], nextBefore: 29 })
    await store.load()
    await store.load(true)
    await store.load()
    expect(ids(store.items)).toEqual([6, 5, 4, 3])
    expect(store.items[1]?.read).toBe(true)
    expect(store.nextBefore).toBe(3)
    await store.load()
    expect(ids(store.items)).toEqual([30, 29])
    expect(store.nextBefore).toBe(29)
  })

  it('미확인 개수는 서버 값만 쓰고 늦게 온 이전 답은 버린다', async () => {
    const store = useNotificationStore()
    let resolveOld!: (value: number) => void
    vi.mocked(api.fetchUnreadCount).mockReturnValueOnce(new Promise((resolve) => { resolveOld = resolve }))
    vi.mocked(api.readNotification).mockResolvedValue(2)
    const old = store.refreshCount()
    await store.read(7)
    resolveOld(3)
    await old
    expect(store.unreadCount).toBe(2)
    vi.mocked(api.fetchUnreadCount).mockRejectedValueOnce(new Error('연결 끊김'))
    await store.refreshCount()
    expect(store.unreadCount).toBe(2)
    store.reset()
    expect(store.unreadCount).toBe(0)
  })

  it('필터를 바꾼 뒤 늦게 온 이전 응답은 버린다', async () => {
    const store = useNotificationStore()
    let resolveFirst!: (value: { content: ServiceNotification[]; nextBefore: null }) => void
    vi.mocked(api.fetchNotifications)
      .mockReturnValueOnce(new Promise((resolve) => { resolveFirst = resolve }))
      .mockResolvedValueOnce({ content: [item(9)], nextBefore: null })
    const first = store.load()
    await store.filter(true)
    resolveFirst({ content: [item(1)], nextBefore: null })
    await first
    expect(ids(store.items)).toEqual([9])
  })
})
