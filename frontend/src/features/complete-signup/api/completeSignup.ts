import { apiClient, getCsrfToken, type ApiSuccessResponse } from '@/shared/api'
import type { CurrentUser } from '@/entities/user'

export async function completeSignup(displayName: string): Promise<CurrentUser> {
  const token = await getCsrfToken()
  const response = await apiClient.post<ApiSuccessResponse<CurrentUser>>('/users/me/signup',
    { displayName }, { headers: { 'X-XSRF-TOKEN': token } })
  return response.data.data
}
