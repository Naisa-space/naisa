import axios from 'axios'

import { ApiClientError, type ApiFailureResponse } from './types'

function isApiFailureResponse(value: unknown): value is ApiFailureResponse {
  if (typeof value !== 'object' || value === null) return false
  const response = value as Partial<ApiFailureResponse>
  return (
    response.success === false &&
    typeof response.error?.code === 'string' &&
    typeof response.error.message === 'string'
  )
}

export function toApiClientError(error: unknown): ApiClientError {
  if (error instanceof ApiClientError) return error
  if (!axios.isAxiosError(error)) {
    return new ApiClientError('NETWORK_ERROR', '서버와 통신할 수 없습니다.')
  }

  const status = error.response?.status
  const body: unknown = error.response?.data
  if (isApiFailureResponse(body)) {
    return new ApiClientError(body.error.code, body.error.message, status)
  }
  if (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT') {
    return new ApiClientError('NETWORK_TIMEOUT', '요청 시간이 초과되었습니다.', status)
  }
  return new ApiClientError('NETWORK_ERROR', '서버와 통신할 수 없습니다.', status)
}
