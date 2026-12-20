import type { MatchState } from '@/entities/moving-match'
import { apiClient, type ApiSuccessResponse } from '@/shared/api'

import type { AdminMatch, AdminMatchDetail, MatchBasis } from '../model/match'
import type { AdminListQuery } from '../model/quote'
import type { Page } from '../model/types'

/** 전체 매칭. 기간은 basis가 고른 사건의 날짜 기준 */
export async function fetchAdminMatches(
  query: AdminListQuery & { state?: readonly MatchState[]; basis?: MatchBasis },
): Promise<Page<AdminMatch>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<AdminMatch>>>('/admin/matches', {
    params: query,
    // 상태는 state=A&state=B로 보낸다.
    paramsSerializer: { indexes: null },
  })
  return data.data
}

export async function fetchAdminMatch(matchId: number): Promise<AdminMatchDetail> {
  const { data } = await apiClient.get<ApiSuccessResponse<AdminMatchDetail>>(`/admin/matches/${matchId}`)
  return data.data
}
