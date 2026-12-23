import { apiClient, type ApiSuccessResponse } from '@/shared/api'
import type { Page } from '../model/types'

export async function fetchInquiryFloorPlan(inquiryId: number, imageId: string): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(
    `/admin/inquiries/${inquiryId}/workspace/floor-plan-images/${encodeURIComponent(imageId)}`,
    { responseType: 'blob' },
  )
  return data
}

/** 문의에 연결된 워크스페이스만 읽는다. 편집 저장소와 실시간 세션을 사용하지 않는다. */
export async function fetchInquiryWorkspace(inquiryId: number): Promise<{ workspaceId: number; pages: Page[] }> {
  const { data } = await apiClient.get<ApiSuccessResponse<{ workspaceId: number; pages: Page[] }>>(
    `/admin/inquiries/${inquiryId}/workspace`,
  )
  return data.data
}
