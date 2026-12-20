import { describe, expect, it } from 'vitest'

import { metricLink } from './stats'

const period = { from: '2026-12-01', to: '2026-12-20' }

describe('운영 통계에서 목록으로', () => {
  it('같은 기간과 같은 기준 시각으로 연다', () => {
    expect(metricLink('matchesCancelled', period)).toEqual({ name: 'admin-matches', query: { ...period, basis: 'CANCELLED' } })
    expect(metricLink('reportsHandled', period)).toEqual({ name: 'admin-reports', query: { ...period, basis: 'HANDLED' } })
    expect(metricLink('requestsPublished', period)).toEqual({ name: 'admin-quotes', query: period })
  })

  it('업체별 수는 그 업체만 남긴다', () => {
    expect(metricLink('offersSubmitted', period, 3))
      .toEqual({ name: 'admin-quotes', query: { ...period, companyId: '3', view: 'offers' } })
  })
})
