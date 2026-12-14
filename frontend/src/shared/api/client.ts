import axios from 'axios'

import { env } from '@/shared/config'

import { ApiClientError } from './types'
import {
  clearAccessToken,
  ensureAccessToken,
  getAccessToken,
  getAccessTokenSubject,
  getAuthGeneration,
} from './authSession'
import { toApiClientError } from './error'

interface AuthRequestState {
  _authRetried?: boolean
  _authGeneration?: number
  _authSubject?: string | null
}

/** 모든 서버 호출이 공유하는 axios 인스턴스. 각 slice의 api/ 에서 이걸 import 해서 써요. */
export const apiClient = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 10_000,
  withCredentials: true,
})

apiClient.interceptors.request.use((config) => {
  const request = config as typeof config & AuthRequestState
  if (request._authGeneration === undefined) {
    request._authGeneration = getAuthGeneration()
    request._authSubject = getAccessTokenSubject()
  }
  const token = getAccessToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  async (error: unknown) => {
    if (!axios.isAxiosError(error)) return Promise.reject(error)

    const status = error.response?.status
    const request = error.config as (typeof error.config & AuthRequestState) | undefined
    const isAuthRequest = request?.url?.startsWith('/auth/') ?? false
    if (status === 401 && request && !request._authRetried && !isAuthRequest) {
      request._authRetried = true
      const sessionChanged = () => request._authGeneration !== getAuthGeneration()
        || request._authSubject !== getAccessTokenSubject()
      if (sessionChanged()) {
        return Promise.reject(
          new ApiClientError('AUTH_SESSION_CHANGED', '인증 상태가 변경되었습니다.', 401),
        )
      }
      try {
        const token = await ensureAccessToken(true)
        if (sessionChanged()) {
          return Promise.reject(
            new ApiClientError('AUTH_SESSION_CHANGED', '인증 상태가 변경되었습니다.', 401),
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
