import { apiClient, getCsrfToken } from '@/shared/api'

/** 인증된 본인만 탈퇴한다. 닉네임이나 회원 ID를 별도로 보내지 않는다. */
export async function withdrawAccount(confirmation: string): Promise<void> {
  await apiClient.post('/users/me/withdrawal', { confirmation }, {
    headers: { 'X-XSRF-TOKEN': await getCsrfToken() },
  })
}
