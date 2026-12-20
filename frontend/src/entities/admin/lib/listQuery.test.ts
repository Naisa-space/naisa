import { describe, expect, it } from 'vitest'

import { ApiClientError } from '@/shared/api'

import { periodError, pickOption, toAdminFailure } from './listQuery'

describe('관리자 목록 조건', () => {
  it('조회 실패를 권한·없음·잘못된 조건·그 밖으로 나눈다', () => {
    expect(toAdminFailure(new ApiClientError('AUTH_ADMIN_403', '', 403)).kind).toBe('FORBIDDEN')
    expect(toAdminFailure(new ApiClientError('QUOTE_404', '', 404)).kind).toBe('NOT_FOUND')
    expect(toAdminFailure(new ApiClientError('COMMON_400', '기간 오류', 400))).toEqual({ kind: 'INVALID', message: '기간 오류' })
    expect(toAdminFailure(new ApiClientError('NETWORK_ERROR', '')).kind).toBe('ERROR')
    expect(toAdminFailure(new Error()).kind).toBe('ERROR')
  })

  it('주소에 적힌 모르는 상태는 무시한다', () => {
    expect(pickOption('OPEN', ['OPEN', 'CLOSED'])).toBe('OPEN')
    expect(pickOption('DRAFT', ['OPEN', 'CLOSED'])).toBeUndefined()
    expect(pickOption(['OPEN'], ['OPEN'])).toBeUndefined()
  })

  it('기간은 양 끝을 포함해 센다', () => {
    expect(periodError('2026-12-20', '2026-12-20', 1)).toBe('')
    expect(periodError('2026-12-19', '2026-12-20', 1)).toContain('1일까지')
    expect(periodError('2026-01-01', '2027-01-01', 366)).toBe('')
    expect(periodError('2026-01-01', '2027-01-02', 366)).toContain('366일')
    expect(periodError('2026-12-21', '2026-12-20')).toContain('늦어요')
    expect(periodError('', '2026-12-20')).toBe('')
  })
})
