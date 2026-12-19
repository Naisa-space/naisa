import type { Page } from '@/entities/quote-offer'
import { apiClient, type ApiSuccessResponse } from '@/shared/api'

import type { MatchQuery, MatchSummary, MovingMatch } from '../model/types'
import { matchParams } from './matchParams'

const base = '/partner/matches'
const get = async <T>(url: string, params?: URLSearchParams) =>
  (await apiClient.get<ApiSuccessResponse<T>>(url, params && { params })).data.data

/** 우리 업체를 고른 매칭 */
export const fetchPartnerMatches = (query: MatchQuery = {}) => get<Page<MatchSummary>>(base, matchParams(query))
export const fetchPartnerMatch = (id: number) => get<MovingMatch>(`${base}/${id}`)
