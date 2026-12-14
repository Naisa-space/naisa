import { apiClient, clearAccessToken, getCsrfToken } from '@/shared/api'

export async function logout(): Promise<void> {
  try {
    const token = await getCsrfToken()
    await apiClient.post('/auth/logout', null, { headers: { 'X-XSRF-TOKEN': token } })
  } finally {
    clearAccessToken()
  }
}
