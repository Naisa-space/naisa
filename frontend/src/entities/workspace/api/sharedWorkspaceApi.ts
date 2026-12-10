import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

export type WorkspaceRole = 'OWNER' | 'EDITOR' | 'VIEWER'

/** 서버에 저장해 함께 편집하는 워크스페이스. 프로젝트 하나에 하나이고 ID도 같다. */
export interface SharedWorkspace {
  id: number
  name: string
  moveDate: string
  role: WorkspaceRole
  owner: { id: number; displayName: string }
  participantCount: number
  createdAt: string
  updatedAt: string
}

/** 이 브라우저에만 있는 워크스페이스는 UUID를 쓴다. */
export const isSharedId = (id: string) => /^\d+$/.test(id)

const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

export async function fetchSharedWorkspaces(): Promise<SharedWorkspace[]> {
  const found: SharedWorkspace[] = []
  for (let page = 0, totalPages = 1; page < totalPages; page++) {
    const { data } = await apiClient.get<
      ApiSuccessResponse<{ content: SharedWorkspace[]; totalPages: number }>
    >('/projects', { params: { page, size: 100 } })
    found.push(...data.data.content)
    totalPages = data.data.totalPages
  }
  return found
}

export async function fetchSharedWorkspace(id: string): Promise<SharedWorkspace> {
  const { data } = await apiClient.get<ApiSuccessResponse<SharedWorkspace>>(`/projects/${id}`)
  return data.data
}

/** 같은 createKey로 다시 요청하면 처음 만든 워크스페이스를 돌려준다. */
export async function createSharedWorkspace(input: {
  name: string
  moveDate: string
  createKey: string
}): Promise<SharedWorkspace> {
  const { data } = await apiClient.post<ApiSuccessResponse<SharedWorkspace>>(
    '/projects',
    input,
    await csrf(),
  )
  return data.data
}

export async function renameSharedWorkspace(
  { id, moveDate }: SharedWorkspace,
  name: string,
): Promise<SharedWorkspace> {
  const { data } = await apiClient.put<ApiSuccessResponse<SharedWorkspace>>(
    `/projects/${id}`,
    { name, moveDate },
    await csrf(),
  )
  return data.data
}
