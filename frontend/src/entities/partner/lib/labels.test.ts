import { describe, expect, it } from 'vitest'

import { ApiClientError } from '@/shared/api'

import { formatBusinessNumber, formatFileSize, partnerErrorMessage } from './labels'

describe('이사업체 표시 형식', () => {
  it('사업자등록번호와 파일 크기를 읽기 쉽게 보여 준다', () => {
    expect(formatBusinessNumber('1248100998')).toBe('124-81-00998')
    expect(formatBusinessNumber(null)).toBe('')
    expect(formatFileSize(512)).toBe('512 B')
    expect(formatFileSize(2 * 1024 * 1024)).toBe('2.0 MB')
  })

  it('서버 검증 문구는 그대로, 알 수 없는 오류는 일반 문구로 보여 준다', () => {
    expect(partnerErrorMessage(new ApiClientError('PARTNER_BN_409', '이미 등록된 사업자등록번호입니다.', 409)))
      .toBe('이미 등록된 사업자등록번호입니다.')
    expect(partnerErrorMessage(new Error('x'))).toContain('잠시 후')
  })
})
