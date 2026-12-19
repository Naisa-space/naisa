import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { ReceivedOffer, ReceivedOfferList, ReceivedOfferSort } from '../model/received'

const base = (projectId: number, requestId: number) => `/projects/${projectId}/quote-requests/${requestId}/offers`

/** 만료·철회한 견적도 상태와 함께 온다. 정렬은 서버가 한다. */
export async function fetchReceivedOffers(
  projectId: number,
  requestId: number,
  sort: ReceivedOfferSort = 'PRICE',
): Promise<ReceivedOfferList> {
  const { data } = await apiClient.get<ApiSuccessResponse<ReceivedOfferList>>(base(projectId, requestId), {
    params: { sort },
  })
  return data.data
}

export async function fetchReceivedOffer(projectId: number, requestId: number, offerId: number): Promise<ReceivedOffer> {
  const { data } = await apiClient.get<ApiSuccessResponse<ReceivedOffer>>(`${base(projectId, requestId)}/${offerId}`)
  return data.data
}

/** 고른 견적 2~4개. 고른 순서대로 온다. */
export async function fetchOfferComparison(
  projectId: number,
  requestId: number,
  offerIds: number[],
): Promise<ReceivedOffer[]> {
  const { data } = await apiClient.get<ApiSuccessResponse<ReceivedOffer[]>>(`${base(projectId, requestId)}/compare`, {
    params: { offerIds: offerIds.join(',') },
  })
  return data.data
}

/** 로그인한 회원의 관심 표시. 여러 번 보내도 결과가 같다. */
export async function setOfferFavorite(
  projectId: number,
  requestId: number,
  offerId: number,
  favorite: boolean,
): Promise<{ offerId: number; favorite: boolean }> {
  const { data } = await apiClient.request<ApiSuccessResponse<{ offerId: number; favorite: boolean }>>({
    method: favorite ? 'PUT' : 'DELETE',
    url: `${base(projectId, requestId)}/${offerId}/favorite`,
    headers: { 'X-XSRF-TOKEN': await getCsrfToken() },
  })
  return data.data
}
