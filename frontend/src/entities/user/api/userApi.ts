import { apiClient, type ApiSuccessResponse } from '@/shared/api'

export interface CurrentUser {
  id: number
  displayName: string
  email: string | null
  signupCompleted: boolean
  provider: 'KAKAO'
  createdAt: string
}

export async function getCurrentUser(): Promise<CurrentUser> {
  const response = await apiClient.get<ApiSuccessResponse<CurrentUser>>('/users/me')
  return response.data.data
}
