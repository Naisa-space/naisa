import { apiClient, getCsrfToken } from '@/shared/api'

export async function logout(): Promise<void> {
  const token = await getCsrfToken()
  await apiClient.post('/auth/logout', null, { headers: { 'X-XSRF-TOKEN': token } })
}
