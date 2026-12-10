import axios from 'axios'

import { env } from '@/shared/config'

import { ApiClientError, type ApiFailureResponse } from './types'

/** 모든 서버 호출이 공유하는 axios 인스턴스. 각 slice의 api/ 에서 이걸 import 해서 써요. */
export const apiClient = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 10_000,
  withCredentials: true,
})

function isApiFailureResponse(value: unknown): value is ApiFailureResponse {
  if (typeof value !== 'object' || value === null) return false

  const response = value as Partial<ApiFailureResponse>
  return (
    response.success === false &&
    typeof response.error?.code === 'string' &&
    typeof response.error.message === 'string'
  )
}

apiClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (!axios.isAxiosError(error)) return Promise.reject(error)

    const status = error.response?.status
    const responseBody: unknown = error.response?.data

    if (isApiFailureResponse(responseBody)) {
      return Promise.reject(
        new ApiClientError(responseBody.error.code, responseBody.error.message, status),
      )
    }

    if (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT') {
      return Promise.reject(new ApiClientError('NETWORK_TIMEOUT', '요청 시간이 초과되었습니다.', status))
    }

    return Promise.reject(
      new ApiClientError('NETWORK_ERROR', '서버와 통신할 수 없습니다.', status),
    )
  },
)
