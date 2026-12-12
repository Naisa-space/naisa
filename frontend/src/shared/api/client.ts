import axios from 'axios'

import { env } from '@/shared/config'

import { ApiClientError } from './types'
import {
  clearAccessToken,
  ensureAccessToken,
  getAccessToken,
  getAccessTokenSubject,
} from './authSession'
import { toApiClientError } from './error'

/** 모든 서버 호출이 공유하는 axios 인스턴스. 각 slice의 api/ 에서 이걸 import 해서 써요. */
export const apiClient = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 10_000,
  withCredentials: true,
})

apiClient.interceptors.request.use((config) => {
  const token = getAccessToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  async (error: unknown) => {
    if (!axios.isAxiosError(error)) return Promise.reject(error)

    const status = error.response?.status
    const request = error.config as (typeof error.config & { _authRetried?: boolean }) | undefined
    const isAuthRequest = request?.url?.startsWith('/auth/') ?? false
    if (status === 401 && request && !request._authRetried && !isAuthRequest) {
      request._authRetried = true
      const originalSubject = getAccessTokenSubject()
      try {
        const token = await ensureAccessToken(true)
        if (originalSubject && getAccessTokenSubject() !== originalSubject) {
          clearAccessToken()
          return Promise.reject(
            new ApiClientError('AUTH_SUBJECT_CHANGED', '로그인 사용자가 변경되었습니다.', 401),
          )
        }
        request.headers.Authorization = `Bearer ${token}`
        return apiClient.request(request)
      } catch (refreshError) {
        const apiError = toApiClientError(refreshError)
        if (apiError.status === 401) clearAccessToken()
        return Promise.reject(apiError)
      }
    }
    return Promise.reject(toApiClientError(error))
  },
)
