import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { AdminListQuery } from '../model/quote'
import type {
  AdminReport,
  AdminReportDetail,
  ModeratedReview,
  ReportBasis,
  ReportResult,
  ReportStatus,
  ReportTargetType,
} from '../model/report'
import type { Page } from '../model/types'

const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

/** 신고 목록. 기간은 basis에 따라 접수한 날이나 처리한 날 기준 */
export async function fetchAdminReports(
  query: Omit<AdminListQuery, 'companyId' | 'q'> & {
    status?: ReportStatus
    targetType?: ReportTargetType
    targetId?: number
    basis?: ReportBasis
  },
): Promise<Page<AdminReport>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<AdminReport>>>('/admin/reports', { params: query })
  return data.data
}

export async function fetchAdminReport(reportId: number): Promise<AdminReportDetail> {
  const { data } = await apiClient.get<ApiSuccessResponse<AdminReportDetail>>(`/admin/reports/${reportId}`)
  return data.data
}

/** 같은 결과를 다시 보내면 서버가 처음 결과를 돌려주고, 다른 결과면 409다. */
export async function handleReport(reportId: number, result: ReportResult, reason: string): Promise<AdminReportDetail> {
  const { data } = await apiClient.post<ApiSuccessResponse<AdminReportDetail>>(
    `/admin/reports/${reportId}/handle`,
    { result, reason },
    await csrf(),
  )
  return data.data
}

/** 리뷰 숨김. 되돌리는 기능은 없다. 이미 숨긴 리뷰면 처음 사유와 시각을 돌려준다. */
export async function hideReview(reviewId: number, reason: string): Promise<ModeratedReview> {
  const { data } = await apiClient.post<ApiSuccessResponse<ModeratedReview>>(
    `/admin/reviews/${reviewId}/hide`,
    { reason },
    await csrf(),
  )
  return data.data
}
