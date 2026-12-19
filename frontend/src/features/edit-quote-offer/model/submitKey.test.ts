import { beforeEach, describe, expect, it } from 'vitest'

import { clearSubmitKey, submitKeyFor } from './submitKey'

describe('submitKeyFor', () => {
  beforeEach(() => clearSubmitKey(1))

  it('같은 내용의 재시도는 같은 키, 고친 내용은 새 키를 쓴다', () => {
    const first = submitKeyFor(1, 'a')
    expect(submitKeyFor(1, 'a')).toBe(first)
    expect(submitKeyFor(1, 'b')).not.toBe(first)
  })

  it('제출에 성공하면 키를 버린다', () => {
    const first = submitKeyFor(1, 'a')
    clearSubmitKey(1)
    expect(submitKeyFor(1, 'a')).not.toBe(first)
  })
})
