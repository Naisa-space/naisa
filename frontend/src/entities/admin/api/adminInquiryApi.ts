import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { AdminInquiry, InquiryStatus } from '../model/inquiry'
import type { Page } from '../model/types'

export async function fetchInquiryPhotos(inquiryId: number): Promise<{ id: number }[]> {
  const { data } = await apiClient.get<ApiSuccessResponse<{ id: number }[]>>(`/inquiries/${inquiryId}/photos`)
  return data.data
}

export async function fetchInquiryPhoto(inquiryId: number, photoId: number): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(`/inquiries/${inquiryId}/photos/${photoId}`, { responseType: 'blob' })
  return data
}


/** 문의 목록. 최근 접수 순 */
export async function fetchAdminInquiries(
  query: { status?: InquiryStatus; page?: number; size?: number },
): Promise<Page<AdminInquiry>> {
  const { data } = await apiClient.get<ApiSuccessResponse<Page<AdminInquiry>>>('/admin/inquiries', { params: query })
  return data.data
}

/** 처리 완료·다시 접수로 바꾸고 관리자 메모를 남긴다. */
export async function changeInquiryStatus(
  inquiryId: number, status: InquiryStatus, memo: string,
): Promise<AdminInquiry> {
  const { data } = await apiClient.post<ApiSuccessResponse<AdminInquiry>>(
    `/admin/inquiries/${inquiryId}/status`,
    { status, memo: memo.trim() || undefined },
    { headers: { 'X-XSRF-TOKEN': await getCsrfToken() } },
  )
  return data.data
}
