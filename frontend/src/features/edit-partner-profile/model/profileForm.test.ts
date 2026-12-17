import { describe, expect, it } from 'vitest'

import { toProfileInput } from './profileForm'

const form = { name: '튼튼이사', representativeName: '김대표', phone: '02-555-1234', businessAddress: '서울', introduction: '' }

describe('업체 프로필 입력', () => {
  it('사업자등록번호·상태 없이 수정 가능한 값만 보낸다', () => {
    expect(toProfileInput(form).input).toEqual({ ...form, introduction: null })
  })

  it('연락처와 필수값을 확인한다', () => {
    expect(Object.keys(toProfileInput({ ...form, phone: '555', name: ' ' }).errors ?? {})).toEqual(['name', 'phone'])
  })
})
