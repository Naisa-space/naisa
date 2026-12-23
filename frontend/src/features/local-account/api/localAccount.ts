import { apiClient, ApiClientError, getCsrfToken } from '@/shared/api'

import type { SignupResult } from '../model/types'

/** 아이디·비밀번호로 가입한다. 성공하면 서버가 refresh 쿠키를 내려 바로 로그인된다. */
export async function signup(loginId: string, password: string): Promise<void> {
  await apiClient.post('/auth/signup', { loginId, password }, {
    headers: { 'X-XSRF-TOKEN': await getCsrfToken() },
  })
}

/** 아이디·비밀번호 로그인. 시연 계정도 같은 주소로 로그인한다. */
export async function loginWithPassword(loginId: string, password: string): Promise<void> {
  await apiClient.post('/auth/login', { loginId, password }, {
    headers: { 'X-XSRF-TOKEN': await getCsrfToken() },
  })
}

/** 가입을 시도하고 폼이 보여 줄 결과로 바꾼다. 409는 아이디 중복이다. */
export async function trySignup(loginId: string, password: string): Promise<SignupResult> {
  try {
    await signup(loginId, password)
    return 'ok'
  } catch (error) {
    if (error instanceof ApiClientError && (error.status === 409 || error.code === 'USER_LOGIN_ID_409')) return 'taken'
    return 'failed'
  }
}
