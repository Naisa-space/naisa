export interface ApiErrorBody {
  code: string
  message: string
}

export interface ApiSuccessResponse<T> {
  success: true
  data: T
}

export interface ApiFailureResponse {
  success: false
  error: ApiErrorBody
}

export type ApiResponse<T> = ApiSuccessResponse<T> | ApiFailureResponse

export class ApiClientError extends Error {
  override readonly name = 'ApiClientError'

  constructor(
    readonly code: string,
    message: string,
    readonly status?: number,
  ) {
    super(message)
  }
}
