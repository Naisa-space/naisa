import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { NotificationSlice } from '../model/types'

const base = '/notifications'
const post = async (path: string, body?: object) => {
  const headers = { 'X-XSRF-TOKEN': await getCsrfToken() }
  return (await apiClient.post<ApiSuccessResponse<{ count: number }>>(`${base}${path}`, body ?? null, { headers })).data.data.count
}

/** 내 알림(최근 순). 이어서 볼 때는 앞 응답의 nextBefore를 before로 보낸다. */
export const fetchNotifications = async (
  query: { unreadOnly?: boolean; before?: number; size?: number } = {},
): Promise<NotificationSlice> =>
  (await apiClient.get<ApiSuccessResponse<NotificationSlice>>(base, { params: query })).data.data

export const fetchUnreadCount = async (): Promise<number> =>
  (await apiClient.get<ApiSuccessResponse<{ count: number }>>(`${base}/unread-count`)).data.data.count

/** 읽음으로 바꾸고 남은 미확인 개수를 받는다. */
export const readNotification = (id: number) => post(`/${id}/read`)
/** 화면에서 본 가장 최근 알림까지만 읽음으로 바꾼다. 그 사이 온 알림은 읽지 않은 채로 남는다. */
export const readNotificationsUpTo = (upToId: number) => post('/read-all', { upToId })
