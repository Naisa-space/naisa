import { describe, expect, it, vi } from 'vitest'
import { effectScope, nextTick, ref } from 'vue'

import { ApiClientError } from '@/shared/api'

import { useAdminLoad } from './useAdminLoad'

const flush = () => new Promise((resolve) => { setTimeout(resolve) })

describe('관리자 조회', () => {
  it('먼저 보낸 조회의 늦은 응답은 버린다', async () => {
    const replies: Record<string, (value: string) => void> = {}
    const key = ref('a')
    const view = effectScope().run(() =>
      useAdminLoad(() => key.value, (value) => new Promise<string>((resolve) => { replies[value] = resolve })))!
    key.value = 'b'
    await nextTick()
    replies.b!('B')
    await flush()
    replies.a!('A')
    await flush()
    expect(view.data.value).toBe('B')
    expect(view.loading.value).toBe(false)
  })

  it('직접 반영한 내용을 진행 중이던 조회가 덮지 않는다', async () => {
    let reply: (value: string) => void = () => undefined
    const view = effectScope().run(() =>
      useAdminLoad(() => 1, () => new Promise<string>((resolve) => { reply = resolve })))!
    view.set('처리 결과')
    expect(view.loading.value).toBe(false)
    reply('이전 상태')
    await flush()
    expect(view.data.value).toBe('처리 결과')
  })

  it('실패를 알리고 다시 시도하면 지운다', async () => {
    const fetcher = vi.fn().mockRejectedValueOnce(new ApiClientError('AUTH_ADMIN_403', '', 403)).mockResolvedValue('ok')
    const view = effectScope().run(() => useAdminLoad(() => 1, fetcher))!
    await flush()
    expect(view.failure.value?.kind).toBe('FORBIDDEN')
    await view.load()
    expect(view.failure.value).toBeNull()
    expect(view.data.value).toBe('ok')
  })
})
