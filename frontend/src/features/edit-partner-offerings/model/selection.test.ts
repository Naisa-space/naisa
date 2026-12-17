import { describe, expect, it } from 'vitest'

import { isDirty, toggleCode } from './selection'

describe('서비스 설정 선택', () => {
  const order = ['SEOUL', 'BUSAN', 'GYEONGGI']

  it('선택을 켜고 끄며 서버 순서를 유지한다', () => {
    expect(toggleCode(['GYEONGGI'], 'SEOUL', order)).toEqual(['SEOUL', 'GYEONGGI'])
    expect(toggleCode(['SEOUL', 'GYEONGGI'], 'SEOUL', order)).toEqual(['GYEONGGI'])
  })

  it('저장된 값과 다를 때만 변경으로 본다', () => {
    expect(isDirty(['SEOUL', 'BUSAN'], ['BUSAN', 'SEOUL'])).toBe(false)
    expect(isDirty(['SEOUL'], ['SEOUL', 'BUSAN'])).toBe(true)
  })
})
