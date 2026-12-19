import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type {
  OfferInput,
  OfferState,
  Page,
  PartnerOffer,
  PartnerOfferRevision,
  PartnerOfferSummary,
  PartnerRequestDetail,
  PartnerRequestInventory,
  PartnerRequestLayout,
  PartnerRequestQuery,
  PartnerRequestSummary,
} from '../model/types'

const requests = '/partner/quote-requests'
const offers = '/partner/quote-offers'
const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })
const get = async <T>(url: string, params?: object) =>
  (await apiClient.get<ApiSuccessResponse<T>>(url, params && { params })).data.data

/** 견적을 낼 수 있는 신규 요청(최근 게시 순) */
export const fetchPartnerRequests = (query: PartnerRequestQuery) =>
  get<Page<PartnerRequestSummary>>(requests, query)
export const fetchPartnerRequest = (id: number) => get<PartnerRequestDetail>(`${requests}/${id}`)
/** 첨부하지 않은 요청이면 서버가 data를 생략하므로 null로 맞춘다. */
export const fetchPartnerRequestInventory = async (id: number) =>
  (await get<PartnerRequestInventory | undefined>(`${requests}/${id}/inventory`)) ?? null
export const fetchPartnerRequestLayout = async (id: number) =>
  (await get<PartnerRequestLayout | undefined>(`${requests}/${id}/layout`)) ?? null

export const fetchPartnerOffers = (query: { state?: OfferState; page?: number; size?: number }) =>
  get<Page<PartnerOfferSummary>>(offers, query)
export const fetchPartnerOffer = (id: number) => get<PartnerOffer>(`${offers}/${id}`)
export const fetchPartnerOfferRevisions = (id: number) => get<PartnerOfferRevision[]>(`${offers}/${id}/revisions`)

/** 같은 submitKey로 다시 보내면 서버가 처음 낸 견적을 돌려준다. */
export async function submitOffer(requestId: number, submitKey: string, offer: OfferInput): Promise<PartnerOffer> {
  const body = { submitKey, offer }
  return (await apiClient.post<ApiSuccessResponse<PartnerOffer>>(`${requests}/${requestId}/offers`, body, await csrf()))
    .data.data
}

/** revision은 화면이 본 값이다. 그 사이 바뀌었으면 OFFER_REVISION_409 */
export async function updateOffer(id: number, revision: number, offer: OfferInput): Promise<PartnerOffer> {
  return (await apiClient.put<ApiSuccessResponse<PartnerOffer>>(`${offers}/${id}`, { revision, offer }, await csrf()))
    .data.data
}

export async function withdrawOffer(id: number, reason?: string): Promise<PartnerOffer> {
  return (
    await apiClient.post<ApiSuccessResponse<PartnerOffer>>(
      `${offers}/${id}/withdraw`,
      { reason: reason ?? null },
      await csrf(),
    )
  ).data.data
}
