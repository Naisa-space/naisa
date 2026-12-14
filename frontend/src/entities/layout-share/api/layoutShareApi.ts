import { apiClient, getCsrfToken, type ApiSuccessResponse } from '@/shared/api'

import type { IssuedLayoutShare, LayoutShareStatus } from '../model/types'

const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

export async function fetchLatestLayoutShare(projectId: number): Promise<LayoutShareStatus | null> {
  const { data } = await apiClient.get<ApiSuccessResponse<LayoutShareStatus | null>>(
    `/projects/${projectId}/layout-shares/latest`,
  )
  return data.data
}

export async function issueLayoutShare(
  projectId: number,
  versionId: number,
  expiresInDays: number,
): Promise<IssuedLayoutShare> {
  const { data } = await apiClient.post<ApiSuccessResponse<IssuedLayoutShare>>(
    `/projects/${projectId}/layout-shares`,
    { versionId, expiresInDays },
    await csrf(),
  )
  return data.data
}

export async function revokeLayoutShare(projectId: number, shareId: number): Promise<void> {
  await apiClient.delete(`/projects/${projectId}/layout-shares/${shareId}`, await csrf())
}

export async function reissueLayoutShare(
  projectId: number,
  shareId: number,
  expiresInDays: number,
): Promise<IssuedLayoutShare> {
  const { data } = await apiClient.post<ApiSuccessResponse<IssuedLayoutShare>>(
    `/projects/${projectId}/layout-shares/${shareId}/reissue`,
    { expiresInDays },
    await csrf(),
  )
  return data.data
}
