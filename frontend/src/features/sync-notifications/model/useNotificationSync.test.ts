import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { effectScope, type EffectScope, nextTick } from 'vue'

import { streamNotifications, useNotificationStore } from '@/entities/notification'
import { useAuthStore } from '@/entities/user'
import { ApiClientError } from '@/shared/api'

import { useNotificationSync } from './useNotificationSync'

vi.mock('@/entities/notification', async (original) => ({
  ...(await original<typeof import('@/entities/notification')>()),
  streamNotifications: vi.fn(),
}))

type Handlers = Parameters<typeof streamNotifications>[0]
const stream = vi.mocked(streamNotifications)
const user = (id: number) => ({ id, signupCompleted: true }) as never
let scope: EffectScope

function start(id: number) {
  const store = useNotificationStore()
  vi.spyOn(store, 'refreshCount').mockResolvedValue()
  vi.spyOn(store, 'catchUp').mockReturnValue()
  useAuthStore().setUser(user(id))
  scope = effectScope()
  scope.run(useNotificationSync)
  return store
}

beforeEach(() => {
  vi.useFakeTimers()
  vi.stubGlobal('document', Object.assign(new EventTarget(), { hidden: false }))
  setActivePinia(createPinia())
  stream.mockReset().mockImplementation(({ signal }) => new Promise((resolve) => {
    signal.addEventListener('abort', () => resolve())
  }))
})
afterEach(() => {
  scope.stop()
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('실시간 알림 연결', () => {
  it('끊기면 간격을 늘려 다시 연결하고, 연결될 때마다 놓친 알림을 채운다', async () => {
    stream.mockRejectedValueOnce(new Error('끊김')).mockImplementationOnce(async ({ onReady }: Handlers) => onReady())
    const store = start(1)
    await vi.advanceTimersByTimeAsync(1_999)
    expect(stream).toHaveBeenCalledTimes(1)
    await vi.advanceTimersByTimeAsync(1)
    expect(stream).toHaveBeenCalledTimes(2)
    expect(store.catchUp).toHaveBeenCalledTimes(1)
    await vi.advanceTimersByTimeAsync(1_000)
    expect(stream).toHaveBeenCalledTimes(3)
  })

  it('로그인이 끝났으면 멈추고, 회원이 바뀌면 이전 연결을 끊는다', async () => {
    stream.mockRejectedValueOnce(new ApiClientError('AUTH_401', '만료', 401))
    start(1)
    await vi.advanceTimersByTimeAsync(60_000)
    expect(stream).toHaveBeenCalledTimes(1)
    useAuthStore().setUser(user(2))
    await nextTick()
    const second = stream.mock.calls[1]?.[0].signal
    useAuthStore().$patch({ user: null })
    await nextTick()
    expect(second?.aborted).toBe(true)
  })

  it('보이지 않는 탭은 연결을 끊고 다시 보이면 연결한다', async () => {
    start(1)
    Object.assign(document, { hidden: true })
    document.dispatchEvent(new Event('visibilitychange'))
    await nextTick()
    expect(stream.mock.calls[0]?.[0].signal.aborted).toBe(true)
    Object.assign(document, { hidden: false })
    document.dispatchEvent(new Event('visibilitychange'))
    await nextTick()
    expect(stream).toHaveBeenCalledTimes(2)
  })
})
