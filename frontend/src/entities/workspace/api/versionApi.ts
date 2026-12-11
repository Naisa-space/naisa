import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { LoadedVersion, Page, WorkspaceVersion } from '../model/types'

interface VersionResponse {
  id: number
  versionNo: number
  /** 자동 버전이면 null */
  name: string | null
  throughSeq: number
  pageCount: number
  savedBy: { id: number; displayName: string }
  /** UTC. 시간대 표시가 없다. */
  createdAt: string
}

const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

/** 서버 시각은 시간대 없이 UTC로 온다. 브라우저 버전과 같은 형식으로 맞춰야 순서대로 섞을 수 있다. */
export const fromServerTime = (value: string) =>
  new Date(/[zZ]|[+-]\d\d:?\d\d$/.test(value) ? value : `${value}Z`).toISOString()

const toVersion = (workspaceId: string, version: VersionResponse): WorkspaceVersion => ({
  id: String(version.id),
  workspaceId,
  name: version.name ?? '',
  createdAt: fromServerTime(version.createdAt),
  pageCount: version.pageCount,
  savedBy: version.savedBy.displayName,
})

/** 최근 버전부터. 페이지는 {@link fetchServerVersion}으로 받는다. */
export async function fetchServerVersions(workspaceId: string): Promise<WorkspaceVersion[]> {
  const { data } = await apiClient.get<ApiSuccessResponse<VersionResponse[]>>(
    `/projects/${workspaceId}/versions`,
  )
  return data.data.map((version) => toVersion(workspaceId, version))
}

export async function fetchServerVersion(
  workspaceId: string,
  versionId: string,
): Promise<LoadedVersion> {
  const { data } = await apiClient.get<
    ApiSuccessResponse<{ version: VersionResponse; pages: Page[] }>
  >(`/projects/${workspaceId}/versions/${versionId}`)
  return { ...toVersion(workspaceId, data.data.version), pages: data.data.pages }
}

/**
 * 서버가 가진 지금 배치를 버전으로 남긴다. 이름이 없으면 자동 버전이고,
 * 마지막 버전 뒤로 바뀐 것이 없으면 서버는 새로 만들지 않고 마지막 버전을 돌려준다.
 */
export async function saveServerVersion(workspaceId: string, name = ''): Promise<WorkspaceVersion> {
  const { data } = await apiClient.post<ApiSuccessResponse<VersionResponse>>(
    `/projects/${workspaceId}/versions`,
    name ? { name } : {},
    await csrf(),
  )
  return toVersion(workspaceId, data.data)
}
