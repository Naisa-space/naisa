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

export async function fetchPublicLayoutShare(token: string): Promise<PublicLayoutShare> {
  const timeout = AbortSignal.timeout(10_000)
  try {
    const response = await fetch(
      `${env.apiBaseUrl}/public/layout-shares/${encodeURIComponent(token)}`,
      {
        method: 'GET',
        credentials: 'omit',
        headers: { Accept: 'application/json' },
        cache: 'no-store',
        referrerPolicy: 'no-referrer',
        signal: timeout,
      },
    )
    const body = (await response.json()) as ApiSuccessResponse<PublicLayoutShare> | ApiFailureResponse
    if (!response.ok || !body.success) {
      const failure = body as ApiFailureResponse
      throw new ApiClientError(
        failure.error?.code ?? 'NETWORK_ERROR',
        failure.error?.message ?? '서버와 통신할 수 없습니다.',
        response.status,
      )
    }
    return body.data
  } catch (error) {
    if (error instanceof ApiClientError) throw error
    const code = error instanceof DOMException && error.name === 'TimeoutError'
      ? 'NETWORK_TIMEOUT'
      : 'NETWORK_ERROR'
    throw new ApiClientError(code, '서버와 통신할 수 없습니다.')
  }
}
