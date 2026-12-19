import { defineStore } from 'pinia'
import { ref } from 'vue'

import { ApiClientError } from '@/shared/api'

import { fetchNotifications, readNotification, readNotificationsUpTo } from '../api/notificationApi'
import type { ServiceNotification } from './types'

const PAGE_SIZE = 20

/** 로그인한 회원의 서비스 알림. 읽음 여부는 서버가 기준이다. */
export const useNotificationStore = defineStore('notification', () => {
  const items = ref<ServiceNotification[]>([])
  const nextBefore = ref<number | null>(null)
  const unreadOnly = ref(false)
  const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')
  const errorMessage = ref('')
  let listRequest = 0

  /** 처음부터 다시 읽거나(more=false) 이어서 읽는다. 겹치면 나중 요청만 반영한다. */
  async function load(more = false): Promise<void> {
    const current = ++listRequest
    status.value = 'loading'
    try {
      const before = more ? (nextBefore.value ?? undefined) : undefined
      const slice = await fetchNotifications({ unreadOnly: unreadOnly.value, before, size: PAGE_SIZE })
      if (current !== listRequest) return
      items.value = more ? merge(items.value, slice.content) : slice.content
      nextBefore.value = slice.nextBefore
      status.value = 'ready'
    } catch (cause) {
      if (current !== listRequest) return
      errorMessage.value = cause instanceof ApiClientError ? cause.message : '알림을 불러오지 못했어요.'
      status.value = 'error'
    }
  }

  function filter(onlyUnread: boolean): Promise<void> {
    unreadOnly.value = onlyUnread
    items.value = []
    nextBefore.value = null
    return load()
  }

  async function read(id: number): Promise<void> {
    if (items.value.find((item) => item.id === id)?.read) return
    await readNotification(id)
    markRead((item) => item.id === id)
  }

  /** 지금 목록에 보이는 가장 최근 알림까지 모두 읽는다. */
  async function readAll(): Promise<void> {
    const latest = items.value[0]
    if (!latest) return
    await readNotificationsUpTo(latest.id)
    markRead((item) => item.id <= latest.id)
  }

  function markRead(match: (item: ServiceNotification) => boolean): void {
    items.value = items.value.map((item) => (match(item) ? { ...item, read: true } : item))
  }

  /** 다른 회원의 알림이 남지 않게 비운다. */
  function reset(): void {
    listRequest++
    items.value = []
    nextBefore.value = null
    unreadOnly.value = false
    status.value = 'idle'
  }

  return { items, nextBefore, unreadOnly, status, errorMessage, load, filter, read, readAll, reset }
})

/** ID로 중복을 없애고 최근 순으로 합친다. 같은 ID면 나중 값이 이긴다. */
function merge(current: ServiceNotification[], incoming: ServiceNotification[]): ServiceNotification[] {
  return [...new Map([...current, ...incoming].map((item) => [item.id, item])).values()].sort((a, b) => b.id - a.id)
}
