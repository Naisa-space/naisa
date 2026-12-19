import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import { fetchOfferComparison, fetchReceivedOffers, setOfferFavorite } from './receivedOfferApi'

vi.mock('@/shared/api', () => ({
  apiClient: { get: vi.fn(), request: vi.fn() },
  getCsrfToken: vi.fn().mockResolvedValue('csrf'),
}))

describe('receivedOfferApi', () => {
  beforeEach(() => vi.clearAllMocks())

  it('정렬 기준과 고른 견적을 요청 경로 안에서 보낸다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue({ data: { data: [] } })
    await fetchReceivedOffers(1, 2, 'SUBMITTED')
    expect(apiClient.get).toHaveBeenCalledWith('/projects/1/quote-requests/2/offers', { params: { sort: 'SUBMITTED' } })
    await fetchOfferComparison(1, 2, [4, 3])
    expect(apiClient.get).toHaveBeenLastCalledWith('/projects/1/quote-requests/2/offers/compare', {
      params: { offerIds: '4,3' },
    })
  })

  it('관심 등록은 PUT, 해제는 DELETE로 보낸다', async () => {
    vi.mocked(apiClient.request).mockResolvedValue({ data: { data: { offerId: 3, favorite: true } } })
    await setOfferFavorite(1, 2, 3, true)
    await setOfferFavorite(1, 2, 3, false)
    expect(vi.mocked(apiClient.request).mock.calls.map(([config]) => config.method)).toEqual(['PUT', 'DELETE'])
    expect(apiClient.request).toHaveBeenCalledWith(expect.objectContaining({
      url: '/projects/1/quote-requests/2/offers/3/favorite', headers: { 'X-XSRF-TOKEN': 'csrf' },
    }))
  })
})
