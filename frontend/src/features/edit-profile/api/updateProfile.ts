import { apiClient, getCsrfToken, type ApiSuccessResponse } from '@/shared/api'
import type { CurrentUser } from '@/entities/user'

export async function updateProfile(displayName: string): Promise<CurrentUser> {
  const token = await getCsrfToken()
  const response = await apiClient.put<ApiSuccessResponse<CurrentUser>>('/users/me', { displayName }, {
    headers: { 'X-XSRF-TOKEN': token },
  })
  return response.data.data
}
