import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { MovingImportResult, MovingInventory } from '../model/types'

const path = (projectId: number) => `/projects/${projectId}/moving-items`
const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

export async function fetchMovingInventory(projectId: number): Promise<MovingInventory> {
  const { data } = await apiClient.get<ApiSuccessResponse<MovingInventory>>(path(projectId))
  return data.data
}

/** 워크스페이스의 보유 가구 중 아직 없는 것만 추가한다. 여러 번 눌러도 중복되지 않는다. */
export async function importOwnedFurniture(projectId: number): Promise<MovingImportResult> {
  const { data } = await apiClient.post<ApiSuccessResponse<MovingImportResult>>(
    `${path(projectId)}/imports`,
    null,
    await csrf(),
  )
  return data.data
}

export async function setMovingItemIncluded(
  projectId: number,
  itemId: number,
  included: boolean,
): Promise<MovingInventory> {
  const { data } = await apiClient.patch<ApiSuccessResponse<MovingInventory>>(
    `${path(projectId)}/${itemId}/inclusion`,
    { included },
    await csrf(),
  )
  return data.data
}
