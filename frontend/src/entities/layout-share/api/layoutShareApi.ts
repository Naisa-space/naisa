import axios from 'axios'

import { apiClient, ApiClientError, getCsrfToken, type ApiFailureResponse, type ApiSuccessResponse } from '@/shared/api'
import { env } from '@/shared/config'

import type { IssuedLayoutShare, LayoutShareStatus, PublicLayoutShare } from '../model/types'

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

const publicClient = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 10_000,
  withCredentials: false,
})

export async function fetchPublicLayoutShare(token: string): Promise<PublicLayoutShare> {
  try {
    const { data } = await publicClient.get<ApiSuccessResponse<PublicLayoutShare>>(
      `/public/layout-shares/${encodeURIComponent(token)}`,
    )
    return data.data
  } catch (error) {
    if (!axios.isAxiosError<ApiFailureResponse>(error)) {
      throw new ApiClientError('NETWORK_ERROR', '서버와 통신할 수 없습니다.')
    }
    const body = error.response?.data
    if (body?.success === false) {
      throw new ApiClientError(body.error.code, body.error.message, error.response?.status)
    }
    throw new ApiClientError('NETWORK_ERROR', '서버와 통신할 수 없습니다.', error.response?.status)
  }
}
