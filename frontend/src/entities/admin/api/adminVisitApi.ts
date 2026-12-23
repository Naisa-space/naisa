import { apiClient, type ApiSuccessResponse } from '@/shared/api'

import type { VisitStats } from '../model/visit'

/** 기간을 비우면 서버가 오늘까지 30일을 돌려준다. 하루 집계는 다음 날 0시 5분에 저장된다. */
export async function fetchVisitStats(query: { from?: string; to?: string }): Promise<VisitStats> {
  const { data } = await apiClient.get<ApiSuccessResponse<VisitStats>>('/admin/visit-stats', { params: query })
  return data.data
}
