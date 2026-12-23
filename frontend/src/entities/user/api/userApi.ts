import { apiClient, type ApiSuccessResponse } from '@/shared/api'

/** USER: 일반 사용자, PARTNER: 승인된 이사업체, ADMIN: 운영 관리자 */
export type UserRole = 'USER' | 'PARTNER' | 'ADMIN'

export interface CurrentUser {
  id: number
  displayName: string
  email: string | null
  signupCompleted: boolean
  provider: 'KAKAO' | 'DEMO' | 'LOCAL'
  createdAt: string
  mibtOnboardingStatus: 'PENDING' | 'COMPLETED' | 'SKIPPED'
  /** 서비스 계정 역할. 화면 안내용이며 서버가 요청마다 다시 확인한다. */
  role: UserRole
  latestMibtResult: {
    id: number
    type: string | null
    completedAt: string
  } | null
}

export async function getCurrentUser(): Promise<CurrentUser> {
  const response = await apiClient.get<ApiSuccessResponse<CurrentUser>>('/users/me')
  return response.data.data
}
