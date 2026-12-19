import { defineStore } from 'pinia'
import { ref } from 'vue'

import { ApiClientError } from '@/shared/api'

import { fetchNotifications, fetchUnreadCount, readNotification, readNotificationsUpTo } from '../api/notificationApi'
import type { NotificationSlice, ServiceNotification } from './types'

const PAGE_SIZE = 20

/** 로그인한 회원의 서비스 알림. 읽음 여부는 서버가 기준이다. */
export const useNotificationStore = defineStore('notification', () => {
  const items = ref<ServiceNotification[]>([])
  const nextBefore = ref<number | null>(null)
  const unreadOnly = ref(false)
  const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')
  const errorMessage = ref('')
  /** 서버가 알려 준 미확인 개수. 목록 일부만 읽은 상태라 화면에서 세지 않는다. */
  const unreadCount = ref(0)
  let listRequest = 0
  let countRequest = 0

  /** 처음부터 다시 읽거나(more=false) 이어서 읽는다. 겹치면 나중 요청만 반영한다. */
  async function load(more = false): Promise<void> {
    const current = ++listRequest
    status.value = 'loading'
    try {
      const before = more ? (nextBefore.value ?? undefined) : undefined
      const slice = await fetchNotifications({ unreadOnly: unreadOnly.value, before, size: PAGE_SIZE })
      if (current !== listRequest) return
      apply(slice, more)
      status.value = 'ready'
    } catch (cause) {
      if (current !== listRequest) return
      errorMessage.value = cause instanceof ApiClientError ? cause.message : '알림을 불러오지 못했어요.'
      status.value = 'error'
    }
  }

  /**
   * 다시 읽은 첫 쪽이 지금 목록과 이어지면 합쳐서, 이어 읽은 옛 알림을 잃지 않는다.
   * 그 사이 많이 와서 이어지지 않으면 새 목록으로 바꾸고, 읽는 동안 실시간으로 온 알림만 남긴다.
   */
  function apply(slice: NotificationSlice, more: boolean): void {
    const loaded = new Set(items.value.map((item) => item.id))
    const connected = slice.content.some((item) => loaded.has(item.id))
    const newest = slice.content[0]?.id ?? 0
    const kept = more || connected ? items.value : items.value.filter((item) => item.id > newest)
    items.value = merge(kept, slice.content)
    if (more || !connected) nextBefore.value = slice.nextBefore
  }

  /** 실시간으로 받은 알림. 같은 ID를 다시 받아도 하나로 남는다. 목록을 연 적이 없으면 개수만 바꾼다. */
  function receive(notification: ServiceNotification): void {
    if (status.value !== 'idle') items.value = merge(items.value, [notification])
    void refreshCount()
  }

  /** 다시 연결한 뒤 놓친 알림을 채운다. */
  function catchUp(): void {
    if (status.value !== 'idle') void load()
    void refreshCount()
  }

  function filter(onlyUnread: boolean): Promise<void> {
    unreadOnly.value = onlyUnread
    items.value = []
    nextBefore.value = null
    return load()
  }

  /** 개수를 바꾸는 요청을 모두 여기로 보낸다. 겹치면 나중에 보낸 요청의 답만 반영한다. */
  async function count(request: () => Promise<number>): Promise<void> {
    const current = ++countRequest
    const value = await request()
    if (current === countRequest) unreadCount.value = value
  }

  /** 실패하면 지금 개수를 그대로 두고 다음 갱신을 기다린다. */
  const refreshCount = () => count(fetchUnreadCount).catch(() => undefined)

  async function read(id: number): Promise<void> {
    if (items.value.find((item) => item.id === id)?.read) return
    await count(() => readNotification(id))
    markRead((item) => item.id === id)
  }

  /** 지금 목록에 보이는 가장 최근 알림까지 모두 읽는다. */
  async function readAll(): Promise<void> {
    const latest = items.value[0]
    if (!latest) return
    await count(() => readNotificationsUpTo(latest.id))
    markRead((item) => item.id <= latest.id)
  }

  function markRead(match: (item: ServiceNotification) => boolean): void {
    items.value = items.value.map((item) => (match(item) ? { ...item, read: true } : item))
  }

  /** 다른 회원의 알림이 남지 않게 비운다. */
  function reset(): void {
    listRequest++
    countRequest++
    unreadCount.value = 0
    items.value = []
    nextBefore.value = null
    unreadOnly.value = false
    status.value = 'idle'
  }

  return { items, nextBefore, unreadOnly, status, errorMessage, unreadCount, load, refreshCount, receive, catchUp, filter, read, readAll, reset }
})

/** ID로 중복을 없애고 최근 순으로 합친다. 같은 ID면 나중 값이 이긴다. */
function merge(current: ServiceNotification[], incoming: ServiceNotification[]): ServiceNotification[] {
  return [...new Map([...current, ...incoming].map((item) => [item.id, item])).values()].sort((a, b) => b.id - a.id)
}
