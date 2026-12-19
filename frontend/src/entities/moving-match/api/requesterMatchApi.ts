import type { Page } from '@/entities/quote-offer'
import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import { type CompanyContact, type MatchQuery, type MatchSelectionInput, type MatchSummary, type MovingMatch, occupyingStates } from '../model/types'
import { matchParams } from './matchParams'

const base = (projectId: number) => `/projects/${projectId}/matches`
const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

/** 같은 selectKey로 다시 보내면 서버가 처음 만든 매칭을 돌려준다. */
export async function selectPartner(projectId: number, requestId: number, input: MatchSelectionInput): Promise<MovingMatch> {
  const url = `/projects/${projectId}/quote-requests/${requestId}/matches`
  return (await apiClient.post<ApiSuccessResponse<MovingMatch>>(url, input, await csrf())).data.data
}

export const fetchProjectMatch = async (projectId: number, matchId: number): Promise<MovingMatch> =>
  (await apiClient.get<ApiSuccessResponse<MovingMatch>>(`${base(projectId)}/${matchId}`)).data.data

/** 확정된 매칭의 소유자만 볼 수 있다. 그 밖에는 서버가 403으로 막는다. */
export const fetchCompanyContact = async (projectId: number, matchId: number): Promise<CompanyContact> =>
  (await apiClient.get<ApiSuccessResponse<CompanyContact>>(`${base(projectId)}/${matchId}/contact`)).data.data

export async function fetchProjectMatches(projectId: number, query: MatchQuery = {}): Promise<Page<MatchSummary>> {
  return (await apiClient.get<ApiSuccessResponse<Page<MatchSummary>>>(base(projectId), { params: matchParams(query) })).data.data
}

/** 내가 소유한 모든 워크스페이스의 매칭 */
export const fetchMyMatches = async (query: MatchQuery = {}): Promise<Page<MatchSummary>> =>
  (await apiClient.get<ApiSuccessResponse<Page<MatchSummary>>>('/matches', { params: matchParams(query) })).data.data

/** 답을 기다리거나 확정·완료한 매칭. 프로젝트마다 많아야 하나다. */
export const fetchCurrentMatch = async (projectId: number): Promise<MatchSummary | null> =>
  (await fetchProjectMatches(projectId, { state: occupyingStates, size: 1 })).content[0] ?? null
