import axios from 'axios'

import { env } from '@/shared/config'

import type { ApiSuccessResponse } from './types'
import { ApiClientError } from './types'
import { toApiClientError } from './error'

interface TokenResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
}

export const authClient = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 10_000,
  withCredentials: true,
})

let accessToken: string | null = null
let expiresAt = 0
let refreshRequest: Promise<string> | null = null
let generation = 0
let accessSubject: string | null = null

authClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => Promise.reject(toApiClientError(error)),
)

export function getAccessToken(): string | null {
  return accessToken
}

export function clearAccessToken(): void {
  generation += 1
  accessToken = null
  expiresAt = 0
  accessSubject = null
}

export function getAccessTokenSubject(): string | null {
  return accessSubject
}

export function getAuthGeneration(): number {
  return generation
}

function tokenSubject(token: string): string | null {
  try {
    const encoded = token.split('.')[1]
    if (!encoded) return null
    const base64 = encoded.replace(/-/g, '+').replace(/_/g, '/')
    const normalized = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=')
    const payload = JSON.parse(globalThis.atob(normalized)) as { sub?: unknown }
    return typeof payload.sub === 'string' ? payload.sub : null
  } catch {
    return null
  }
}

function remember(response: TokenResponse): string {
  const nextSubject = tokenSubject(response.accessToken)
  if (nextSubject !== accessSubject) generation += 1
  accessToken = response.accessToken
  expiresAt = Date.now() + response.expiresIn * 1_000
  accessSubject = nextSubject
  return accessToken
}

async function csrfHeader(): Promise<Record<string, string>> {
  const response = await authClient.get<ApiSuccessResponse<{ token: string }>>('/auth/csrf')
  return { 'X-XSRF-TOKEN': response.data.data.token }
}

async function requestToken(path: '/auth/exchange' | '/auth/refresh'): Promise<string> {
  const requestGeneration = generation
  const response = await authClient.post<ApiSuccessResponse<TokenResponse>>(path, null, {
    headers: await csrfHeader(),
  })
  if (requestGeneration !== generation) {
    throw new ApiClientError('AUTH_SESSION_CHANGED', '인증 상태가 변경되었습니다.', 401)
  }
  return remember(response.data.data)
}

function clearIfRejected(error: unknown): never {
  const apiError = toApiClientError(error)
  if (apiError.status === 401) clearAccessToken()
  throw apiError
}

export async function exchangeLoginToken(): Promise<string> {
  if (refreshRequest) return refreshRequest
  refreshRequest = requestToken('/auth/exchange')
    .catch(clearIfRejected)
    .finally(() => { refreshRequest = null })
  return refreshRequest
}

/** 동시에 여러 요청이 만료되어도 Refresh Token은 한 번만 회전시킨다. */
export async function ensureAccessToken(force = false): Promise<string> {
  if (!force && accessToken && expiresAt - Date.now() > 10_000) return accessToken
  if (refreshRequest) return refreshRequest
  refreshRequest = requestToken('/auth/refresh')
    .catch(clearIfRejected)
    .finally(() => { refreshRequest = null })
  return refreshRequest
}
