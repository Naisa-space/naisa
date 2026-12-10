import { apiClient } from './client'
import type { ApiSuccessResponse } from './types'

export async function getCsrfToken(): Promise<string> {
  const response = await apiClient.get<ApiSuccessResponse<{ token: string }>>('/auth/csrf')
  return response.data.data.token
}
