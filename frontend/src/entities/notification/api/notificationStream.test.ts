import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { ensureAccessToken } from '@/shared/api'

import { streamNotifications } from './notificationStream'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  ensureAccessToken: vi.fn(async (force?: boolean) => (force ? 'new' : 'old')),
}))
const fetchMock = vi.fn<typeof fetch>()
beforeEach(() => vi.stubGlobal('fetch', fetchMock.mockReset()))
afterEach(() => vi.unstubAllGlobals())
const handlers = () => ({ signal: new AbortController().signal, onReady: vi.fn(), onNotification: vi.fn() })

describe('알림 스트림', () => {
  it('만료된 토큰을 한 번 갱신하고 이벤트를 나눠 전한다', async () => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 401 })).mockResolvedValueOnce(
      new Response('event:ready\ndata:{}\n\n:ping\n\nid:7\nevent:notification\ndata:{"id":7}\n\n'))
    const given = handlers()
    await streamNotifications(given)
    expect(ensureAccessToken).toHaveBeenLastCalledWith(true)
    expect(fetchMock.mock.lastCall?.[1]?.headers).toMatchObject({ Authorization: 'Bearer new' })
    expect(given.onReady).toHaveBeenCalledTimes(1)
    expect(given.onNotification).toHaveBeenCalledExactlyOnceWith({ id: 7 })
  })

  it('연결하지 못하면 상태 코드와 함께 알린다', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 503 }))
    await expect(streamNotifications(handlers())).rejects.toMatchObject({ status: 503 })
  })
})
