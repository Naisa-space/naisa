import { describe, expect, it } from 'vitest'

import { createSelectKey, isPhone } from './selectKey'

describe('업체 선택 키', () => {
  it('같은 내용은 같은 키, 바뀐 내용은 새 키를 쓴다', () => {
    const keyFor = createSelectKey()
    const first = keyFor('견적 1')
    expect(keyFor('견적 1')).toBe(first)
    expect(keyFor('견적 2')).not.toBe(first)
  })

  it('연락처 형식을 확인한다', () => {
    expect(['010-0000-0000', '01000000000', '02-000-0000'].every(isPhone)).toBe(true)
    expect(['', '1234', '010-0000', '전화'].some(isPhone)).toBe(false)
  })
})
