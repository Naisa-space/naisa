import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import { fetchAdminMatches } from './adminMatchApi'
import { fetchAdminQuoteOffers, fetchAdminQuoteRequest, fetchAdminQuoteRequests } from './adminQuoteApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never

beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(apiClient.get).mockResolvedValue(respond({ content: [] }))
})

describe('관리자 운영 API', () => {
  it('견적 현황은 상태·업체·기간을 쿼리로 보낸다', async () => {
    await fetchAdminQuoteRequests({ status: 'OPEN', q: '가온', from: '2026-12-01', to: '2026-12-20', page: 0 })
    expect(apiClient.get).toHaveBeenLastCalledWith('/admin/quote-requests',
      { params: { status: 'OPEN', q: '가온', from: '2026-12-01', to: '2026-12-20', page: 0 } })
    await fetchAdminQuoteOffers({ state: 'VALID', companyId: 3 })
    expect(apiClient.get).toHaveBeenLastCalledWith('/admin/quote-offers', { params: { state: 'VALID', companyId: 3 } })
    await fetchAdminQuoteRequest(7)
    expect(apiClient.get).toHaveBeenLastCalledWith('/admin/quote-requests/7')
  })

  it('매칭 상태는 대괄호 없이 여러 번 보낸다', async () => {
    const { apiClient: real } = await vi.importActual<typeof import('@/shared/api')>('@/shared/api')
    await fetchAdminMatches({ state: ['CONFIRMED', 'CANCEL_PENDING'], basis: 'SELECTED' })
    const config = vi.mocked(apiClient.get).mock.calls[0]![1]!
    expect(real.getUri({ url: '/admin/matches', ...config }))
      .toContain('/admin/matches?state=CONFIRMED&state=CANCEL_PENDING&basis=SELECTED')
  })
})
