import { describe, expect, it } from 'vitest'

import { ApiClientError } from '@/shared/api'

import { adminReasonError, isStaleReportError, reportErrorMessage } from './report'

describe('신고 처리', () => {
  it('사유는 앞뒤 공백을 빼고 1~500자다', () => {
    expect(adminReasonError('  ')).not.toBe('')
    expect(adminReasonError(' 확인함 ')).toBe('')
    expect(adminReasonError('가'.repeat(500))).toBe('')
    expect(adminReasonError('가'.repeat(501))).not.toBe('')
  })

  it('먼저 처리됐거나 지워진 대상은 다시 읽게 한다', () => {
    const handled = new ApiClientError('REPORT_STATE_409', '', 409)
    expect(isStaleReportError(handled)).toBe(true)
    expect(reportErrorMessage(handled)).toContain('먼저')
    expect(isStaleReportError(new ApiClientError('REVIEW_404', '', 404))).toBe(true)
    expect(isStaleReportError(new ApiClientError('NETWORK_TIMEOUT', ''))).toBe(false)
  })
})
