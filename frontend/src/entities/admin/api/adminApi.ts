import type { PartnerApplication, PartnerApprovalStatus, PartnerProfile, PartnerServiceStatus } from '@/entities/partner'
import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { AdminDashboard, AuditLog, Page, PartnerSummary, ReviewDetail, ReviewSummary } from '../model/types'

const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })
const applications = '/admin/partner-applications'

export async function fetchAdminDashboard(): Promise<AdminDashboard> {
  const { data } = await apiClient.get<ApiSuccessResponse<AdminDashboard>>('/admin/dashboard')
  return data.data
}

export async function fetchApplications(query: {
  status?: PartnerApprovalStatus
  q?: string
  page?: number
  size?: number
}): Promise<Page<ReviewSummary>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<ReviewSummary>>>(applications, { params: query })
  return data.data
}

export async function fetchApplicationDetail(companyId: number): Promise<ReviewDetail> {
  const { data } = await apiClient.get<ApiSuccessResponse<ReviewDetail>>(`${applications}/${companyId}`)
  return data.data
}

/** 비공개 증빙. 관리자 인증 헤더가 필요해 Blob으로 받는다. */
export async function downloadApplicationDocument(companyId: number, documentId: number): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(`${applications}/${companyId}/documents/${documentId}`, {
    responseType: 'blob',
  })
  return data
}

/** 같은 승인을 반복하면 서버가 현재 결과를 돌려준다. */
export async function approveApplication(companyId: number): Promise<PartnerApplication> {
  const { data } = await apiClient.post<ApiSuccessResponse<PartnerApplication>>(
    `${applications}/${companyId}/approve`,
    null,
    await csrf(),
  )
  return data.data
}

export async function rejectApplication(companyId: number, reason: string): Promise<PartnerApplication> {
  const { data } = await apiClient.post<ApiSuccessResponse<PartnerApplication>>(
    `${applications}/${companyId}/reject`,
    { reason },
    await csrf(),
  )
  return data.data
}

export async function fetchPartners(query: {
  serviceStatus?: PartnerServiceStatus
  q?: string
  page?: number
  size?: number
}): Promise<Page<PartnerSummary>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<PartnerSummary>>>('/admin/partners', { params: query })
  return data.data
}

/** 정지(사유 필수)·해제. 같은 상태 요청은 서버가 바꾸지 않는다. */
export async function updatePartnerServiceStatus(
  companyId: number,
  status: PartnerServiceStatus,
  reason?: string,
): Promise<PartnerProfile> {
  const { data } = await apiClient.patch<ApiSuccessResponse<PartnerProfile>>(
    `/admin/partners/${companyId}/service-status`,
    { status, reason: reason ?? null },
    await csrf(),
  )
  return data.data
}

export async function fetchAuditLogs(query: {
  targetType?: string
  targetId?: number
  page?: number
  size?: number
}): Promise<Page<AuditLog>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<AuditLog>>>('/admin/audit-logs', { params: query })
  return data.data
}
