import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { MovingImportResult, MovingInventory, MovingItemKind } from '../model/types'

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

/** 박스·기타 추가와 품목 수정에 쓰는 전체 값. 치수는 mm이며 비우면 null이다. */
export interface MovingItemRequest {
  kind: MovingItemKind
  name: string
  roomId: string | null
  quantity: number
  widthMm: number | null
  depthMm: number | null
  heightMm: number | null
}

export async function createMovingItem(projectId: number, request: MovingItemRequest): Promise<MovingInventory> {
  const { data } = await apiClient.post<ApiSuccessResponse<MovingInventory>>(path(projectId), request, await csrf())
  return data.data
}

export async function updateMovingItem(
  projectId: number,
  itemId: number,
  request: MovingItemRequest,
): Promise<MovingInventory> {
  const { data } = await apiClient.put<ApiSuccessResponse<MovingInventory>>(
    `${path(projectId)}/${itemId}`,
    request,
    await csrf(),
  )
  return data.data
}

/** 자동 생성 품목을 삭제하면 다시 가져와도 복원되지 않는다(API 명세의 삭제 후 재생성 정책). */
export async function deleteMovingItem(projectId: number, itemId: number): Promise<MovingInventory> {
  const { data } = await apiClient.delete<ApiSuccessResponse<MovingInventory>>(
    `${path(projectId)}/${itemId}`,
    await csrf(),
  )
  return data.data
}
