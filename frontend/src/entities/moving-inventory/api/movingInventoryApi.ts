import { apiClient, type ApiSuccessResponse } from '@/shared/api'

import type { MovingInventory } from '../model/types'

const path = (projectId: number) => `/projects/${projectId}/moving-items`

export async function fetchMovingInventory(projectId: number): Promise<MovingInventory> {
  const { data } = await apiClient.get<ApiSuccessResponse<MovingInventory>>(path(projectId))
  return data.data
}
