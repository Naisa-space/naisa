import { apiClient, type ApiSuccessResponse } from '@/shared/api'

import type { AdminListQuery } from '../model/quote'
import type { CompanyOperationStats, OperationStats } from '../model/stats'
import type { Page } from '../model/types'

/** 기간을 비우면 서버가 오늘까지 30일을 센다. */
export async function fetchOperationStats(query: { from?: string; to?: string }): Promise<OperationStats> {
  const { data } = await apiClient.get<ApiSuccessResponse<OperationStats>>('/admin/operation-stats', { params: query })
  return data.data
}

export async function fetchCompanyOperationStats(
  query: Omit<AdminListQuery, 'companyId'>,
): Promise<Page<CompanyOperationStats>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<CompanyOperationStats>>>(
    '/admin/operation-stats/companies',
    { params: query },
  )
  return data.data
}
