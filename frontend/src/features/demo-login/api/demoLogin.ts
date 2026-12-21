import { apiClient, getCsrfToken, type ApiSuccessResponse } from '@/shared/api'

export async function isDemoLoginAvailable(): Promise<boolean> {
  try {
    const response = await apiClient.get<ApiSuccessResponse<boolean>>('/auth/demo')
    return response.data.data === true
  } catch {
    return false
  }
}

export async function loginDemo(loginId: string, password: string): Promise<void> {
  await apiClient.post('/auth/demo', { loginId, password }, {
    headers: { 'X-XSRF-TOKEN': await getCsrfToken() },
  })
}
