import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

export type WorkspaceRole = 'OWNER' | 'EDITOR' | 'VIEWER'

/** 서버에 저장해 함께 편집하는 워크스페이스. 프로젝트 하나에 하나이고 ID도 같다. */
export interface SharedWorkspace {
  id: number
  /** 프로젝트 ID와 같다. */
  workspaceId: number
  name: string
  moveDate: string | null
  address: string | null
  role: WorkspaceRole
  owner: { id: number; displayName: string }
  participantCount: number
  createdAt: string
  updatedAt: string
}

/** 이 브라우저에만 있는 워크스페이스는 UUID를 쓴다. */
export const isSharedId = (id: string) => /^\d+$/.test(id)

const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

export async function fetchSharedWorkspace(id: string): Promise<SharedWorkspace> {
  const { data } = await apiClient.get<ApiSuccessResponse<SharedWorkspace>>(`/projects/${id}`)
  return data.data
}

/**
 * 같은 createKey로 다시 요청하면 처음 만든 워크스페이스를 돌려준다.
 * 취소한 요청이 먼저 만들었고 그 뒤 이름이나 이사일을 바꿨다면, 지금 고른 값으로 맞춘다.
 */
export async function createSharedWorkspace(input: {
  name: string
  moveDate: string | null
  createKey: string
}): Promise<SharedWorkspace> {
  const { data } = await apiClient.post<ApiSuccessResponse<SharedWorkspace>>(
    '/projects',
    input,
    await csrf(),
  )
  const created = data.data
  if (created.name === input.name && created.moveDate === input.moveDate) return created
  return updateSharedWorkspace(created.id, {
    name: input.name,
    moveDate: input.moveDate,
    address: created.address,
  })
}

/** 수정 API는 보내지 않은 값을 지우므로 이름·이사일·주소를 모두 보낸다. */
async function updateSharedWorkspace(
  id: number,
  values: Pick<SharedWorkspace, 'name' | 'moveDate' | 'address'>,
): Promise<SharedWorkspace> {
  const { data } = await apiClient.put<ApiSuccessResponse<SharedWorkspace>>(
    `/projects/${id}`,
    values,
    await csrf(),
  )
  return data.data
}

/**
 * 수정 API는 보내지 않은 이사일과 주소를 지우므로, 최신 값을 받아 그대로 보낸다.
 * 읽은 뒤 다른 화면에서 이사일·주소를 바꾸면 덮을 수 있다. 이름만 바꾸는 API가 생기면 그쪽을 쓴다.
 */
export async function renameSharedWorkspace(
  { id }: SharedWorkspace,
  name: string,
): Promise<SharedWorkspace> {
  const { moveDate, address } = await fetchSharedWorkspace(String(id))
  return updateSharedWorkspace(id, { name, moveDate, address })
}
