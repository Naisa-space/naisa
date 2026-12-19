import { describe, expect, it } from 'vitest'

import { ApiClientError } from '@/shared/api'

import { codeLabel, formatRemaining, formatWon, offerErrorMessage } from './labels'

describe('견적 표시', () => {
  it('금액과 남은 시간을 보여 준다', () => {
    const now = Date.parse('2027-01-01T00:00:00Z')
    expect(formatWon(1_000_000)).toBe('1,000,000원')
    expect(formatRemaining('2027-01-03T05:00:00', now)).toBe('2일 5시간 남음')
    expect(formatRemaining('2027-01-01T01:30:00', now)).toBe('1시간 30분 남음')
    expect(formatRemaining('2027-01-01T00:00:00', now)).toBe('')
  })

  it('모르는 코드는 그대로 둔다', () => {
    expect(codeLabel([{ code: 'SEOUL', label: '서울특별시' }], 'SEOUL')).toBe('서울특별시')
    expect(codeLabel(undefined, 'SEOUL')).toBe('SEOUL')
  })

  it('견적 오류는 서버 문구를, 통신 오류는 안내 문구를 쓴다', () => {
    expect(offerErrorMessage(new ApiClientError('OFFER_CLOSED_409', '모집이 끝난 요청입니다.'))).toBe('모집이 끝난 요청입니다.')
    expect(offerErrorMessage(new ApiClientError('NETWORK_ERROR', 'x'))).toContain('연결하지 못했어요')
  })
})
