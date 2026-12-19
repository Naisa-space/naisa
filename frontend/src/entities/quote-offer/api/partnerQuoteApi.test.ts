import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import type { OfferInput } from '../model/types'
import {
  fetchPartnerOffers,
  fetchPartnerRequestInventory,
  fetchPartnerRequestLayout,
  fetchPartnerRequests,
  submitOffer,
  updateOffer,
  withdrawOffer,
} from './partnerQuoteApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }
const offer: OfferInput = {
  baseWon: 800_000, details: [], fixedExtras: [], totalWon: 800_000, conditionalExtras: [], includedServices: [],
  vehicleSize: 'TON_5', vehicleCount: 1, crewCount: 3, validUntilDate: '2027-01-10',
}

beforeEach(() => vi.clearAllMocks())

describe('업체 견적 API', () => {
  it('목록 조건을 쿼리로 보낸다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond({ content: [] }))
    await fetchPartnerRequests({ fromRegion: 'SEOUL', page: 1 })
    await fetchPartnerOffers({ state: 'VALID' })
    expect(apiClient.get).toHaveBeenNthCalledWith(1, '/partner/quote-requests',
      { params: { fromRegion: 'SEOUL', page: 1 } })
    expect(apiClient.get).toHaveBeenNthCalledWith(2, '/partner/quote-offers', { params: { state: 'VALID' } })
  })

  it('첨부하지 않아 data가 없으면 null이다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond())
    expect(await fetchPartnerRequestInventory(3)).toBeNull()
    expect(await fetchPartnerRequestLayout(3)).toBeNull()
  })

  it('제출·수정·철회를 CSRF와 함께 보낸다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond({ id: 1 }))
    vi.mocked(apiClient.put).mockResolvedValue(respond({ id: 1 }))
    await submitOffer(3, 'key', offer)
    expect(apiClient.post).toHaveBeenCalledWith('/partner/quote-requests/3/offers', { submitKey: 'key', offer }, csrf)
    await updateOffer(1, 2, offer)
    expect(apiClient.put).toHaveBeenCalledWith('/partner/quote-offers/1', { revision: 2, offer }, csrf)
    await withdrawOffer(1)
    expect(apiClient.post).toHaveBeenLastCalledWith('/partner/quote-offers/1/withdraw', { reason: null }, csrf)
  })
})
