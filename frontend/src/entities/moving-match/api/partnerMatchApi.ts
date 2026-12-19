import type { Page, PartnerRequestLayout } from '@/entities/quote-offer'
import { apiClient, type ApiSuccessResponse } from '@/shared/api'

import type { CustomerContact, MatchQuery, MatchSummary, MovingMatch } from '../model/types'
import { matchParams } from './matchParams'

const base = '/partner/matches'
const get = async <T>(url: string, params?: URLSearchParams) =>
  (await apiClient.get<ApiSuccessResponse<T>>(url, params && { params })).data.data

/** 우리 업체를 고른 매칭 */
export const fetchPartnerMatches = (query: MatchQuery = {}) => get<Page<MatchSummary>>(base, matchParams(query))
export const fetchPartnerMatch = (id: number) => get<MovingMatch>(`${base}/${id}`)
/** 확정된 업체만 볼 수 있다. 확정 전이거나 취소된 매칭은 서버가 403으로 막는다. */
export const fetchCustomerContact = (id: number) => get<CustomerContact>(`${base}/${id}/contact`)
/** 요청을 게시할 때 고정한 현장 배치도. 첨부하지 않았으면 null */
export const fetchMatchLayout = async (id: number) =>
  (await get<PartnerRequestLayout | undefined>(`${base}/${id}/layout`)) ?? null
