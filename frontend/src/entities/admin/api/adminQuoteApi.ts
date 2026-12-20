import type { OfferState } from '@/entities/quote-offer'
import { apiClient, type ApiSuccessResponse } from '@/shared/api'

import type { AdminListQuery, AdminQuoteDetail, AdminQuoteOffer, AdminQuoteRequest, AdminQuoteStatus } from '../model/quote'
import type { Page } from '../model/types'

/** 전체 견적 요청. 기간은 게시한 날 기준 */
export async function fetchAdminQuoteRequests(
  query: AdminListQuery & { status?: AdminQuoteStatus },
): Promise<Page<AdminQuoteRequest>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<AdminQuoteRequest>>>('/admin/quote-requests', { params: query })
  return data.data
}

export async function fetchAdminQuoteRequest(requestId: number): Promise<AdminQuoteDetail> {
  const { data } = await apiClient.get<ApiSuccessResponse<AdminQuoteDetail>>(`/admin/quote-requests/${requestId}`)
  return data.data
}

/** 업체가 제출한 견적. 기간은 처음 제출한 날 기준 */
export async function fetchAdminQuoteOffers(
  query: AdminListQuery & { state?: OfferState },
): Promise<Page<AdminQuoteOffer>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<AdminQuoteOffer>>>('/admin/quote-offers', { params: query })
  return data.data
}
