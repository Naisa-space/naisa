import { describe, expect, it } from 'vitest'

import { documentFileError, isValidBusinessNumber, toBusinessInfo } from './businessInfoForm'

const form = {
  name: ' 튼튼이사 ', businessNumber: '124-81-00998', representativeName: '김대표', phone: '010-1234-5678',
  businessAddress: '서울시 강남구', introduction: '  ',
}

describe('사업자 정보 입력', () => {
  it('사업자등록번호 검증번호를 서버와 같은 규칙으로 확인한다', () => {
    expect(isValidBusinessNumber('124-81-00998')).toBe(true)
    expect(isValidBusinessNumber('2208162517')).toBe(true)
    expect(isValidBusinessNumber('124-81-00997')).toBe(false)
    expect(isValidBusinessNumber('12481')).toBe(false)
  })

  it('값을 정리해 요청으로 만들고 빈 소개는 null로 보낸다', () => {
    expect(toBusinessInfo(form).info).toMatchObject({ name: '튼튼이사', introduction: null })
  })

  it('잘못된 칸마다 오류를 알려 준다', () => {
    const result = toBusinessInfo({ ...form, businessNumber: '1234567890', phone: '1234', representativeName: '' })
    expect(Object.keys(result.errors ?? {})).toEqual(['businessNumber', 'representativeName', 'phone'])
  })

  it('형식·크기가 맞지 않는 증빙을 먼저 거른다', () => {
    expect(documentFileError(new File(['%PDF-'], 'a.pdf', { type: 'application/pdf' }))).toBeNull()
    expect(documentFileError(new File(['x'], 'memo.txt', { type: 'text/plain' }))).toContain('PDF')
    expect(documentFileError(new File([], 'empty.pdf'))).toContain('빈 파일')
  })
})
