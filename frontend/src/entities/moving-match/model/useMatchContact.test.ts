import { beforeEach, describe, expect, it, vi } from 'vitest'
import { effectScope, nextTick, ref } from 'vue'

import type { MatchState, MovingMatch } from './types'
import { useMatchContact } from './useMatchContact'

const at = (state: MatchState) => ({ id: 1, state }) as MovingMatch
const flush = () => new Promise((resolve) => setTimeout(resolve))

describe('매칭 연락처', () => {
  const fetcher = vi.fn(async () => ({ phone: '010-0000-0000' }))
  beforeEach(() => fetcher.mockClear())

  it('확정된 뒤에만 부르고 취소가 확정되면 지운다', async () => {
    const match = ref<MovingMatch | null>(at('PENDING'))
    const scope = effectScope()
    const { contact } = scope.run(() => useMatchContact(match, fetcher))!
    expect(fetcher).not.toHaveBeenCalled()

    match.value = at('CONFIRMED')
    await flush()
    expect(contact.value).toEqual({ phone: '010-0000-0000' })
    match.value = at('CANCEL_PENDING')
    await flush()
    expect(fetcher).toHaveBeenCalledTimes(1)

    match.value = at('CANCELLED')
    await nextTick()
    expect(contact.value).toBeNull()
    expect(fetcher).toHaveBeenCalledTimes(1)
    scope.stop()
  })

  it('늦게 온 연락처는 취소된 뒤에 보이지 않는다', async () => {
    let resolve: (value: { phone: string }) => void = () => undefined
    const match = ref<MovingMatch | null>(at('CONFIRMED'))
    const scope = effectScope()
    const { contact } = scope.run(() => useMatchContact(match, () => new Promise<{ phone: string }>((done) => { resolve = done })))!
    match.value = at('CANCELLED')
    await nextTick()
    resolve({ phone: '010-0000-0000' })
    await flush()
    expect(contact.value).toBeNull()
    scope.stop()
  })
})
