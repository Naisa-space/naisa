import { describe, expect, it, vi } from 'vitest'
import { reactive } from 'vue'

import { ApiClientError } from '@/shared/api'

import { useAdminAction } from './useAdminAction'

describe('관리자 조치', () => {
  it('응답이 올 때까지 같은 조치도, 함께 쓰는 다른 조치도 보내지 않는다', async () => {
    const lock = reactive({ busy: false })
    let finish: (value: string) => void = () => undefined
    const send = vi.fn(() => new Promise<string>((resolve) => { finish = resolve }))
    const other = vi.fn(async () => 'x')
    const done = vi.fn()
    const handle = useAdminAction(lock, send, done, vi.fn())
    const hide = useAdminAction(lock, other, vi.fn(), vi.fn())
    handle.reason.value = ' 확인함 '
    hide.reason.value = '욕설'
    const first = handle.submit()
    await handle.submit()
    await hide.submit()
    hide.start()
    expect(send).toHaveBeenCalledExactlyOnceWith('확인함')
    expect(other).not.toHaveBeenCalled()
    expect(hide.open.value).toBe(false)
    finish('ok')
    await first
    expect(done).toHaveBeenCalledWith('ok')
    expect(lock.busy).toBe(false)
  })

  it('사유가 없으면 보내지 않고, 먼저 처리된 신고는 창을 닫고 알린다', async () => {
    const send = vi.fn().mockRejectedValue(new ApiClientError('REPORT_STATE_409', '', 409))
    const stale = vi.fn()
    const action = useAdminAction({ busy: false }, send, vi.fn(), stale)
    action.start()
    await action.submit()
    expect(send).not.toHaveBeenCalled()
    expect(action.error.value).not.toBe('')
    action.reason.value = '확인함'
    await action.submit()
    expect(stale).toHaveBeenCalledOnce()
    expect(action.open.value).toBe(false)
  })

  it('연결 실패면 사유를 남겨 다시 보낼 수 있다', async () => {
    const action = useAdminAction({ busy: false }, vi.fn().mockRejectedValue(new Error()), vi.fn(), vi.fn())
    action.start()
    action.reason.value = '확인함'
    await action.submit()
    expect(action.open.value).toBe(true)
    expect(action.reason.value).toBe('확인함')
    expect(action.error.value).not.toBe('')
  })
})
