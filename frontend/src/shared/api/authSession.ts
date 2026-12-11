import axios from 'axios'

import { env } from '@/shared/config'

import type { ApiSuccessResponse } from './types'

interface TokenResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
}

const authClient = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 10_000,
  withCredentials: true,
})

let accessToken: string | null = null
let expiresAt = 0
let refreshRequest: Promise<string> | null = null

export function getAccessToken(): string | null {
  return accessToken
}

export function clearAccessToken(): void {
  accessToken = null
  expiresAt = 0
}

function remember(response: TokenResponse): string {
  accessToken = response.accessToken
  expiresAt = Date.now() + response.expiresIn * 1_000
  return accessToken
}

async function csrfHeader(): Promise<Record<string, string>> {
  const response = await authClient.get<ApiSuccessResponse<{ token: string }>>('/auth/csrf')
  return { 'X-XSRF-TOKEN': response.data.data.token }
}

async function requestToken(path: '/auth/exchange' | '/auth/refresh'): Promise<string> {
  const response = await authClient.post<ApiSuccessResponse<TokenResponse>>(path, null, {
    headers: await csrfHeader(),
  })
  return remember(response.data.data)
}

export async function exchangeLoginToken(): Promise<string> {
  if (refreshRequest) return refreshRequest
  refreshRequest = requestToken('/auth/exchange')
    .catch((error: unknown) => {
      clearAccessToken()
      throw error
    })
    .finally(() => { refreshRequest = null })
  return refreshRequest
}

/** 동시에 여러 요청이 만료되어도 Refresh Token은 한 번만 회전시킨다. */
export async function ensureAccessToken(force = false): Promise<string> {
  if (!force && accessToken && expiresAt - Date.now() > 10_000) return accessToken
  if (refreshRequest) return refreshRequest
  refreshRequest = requestToken('/auth/refresh')
    .catch((error: unknown) => {
      clearAccessToken()
      throw error
    })
    .finally(() => { refreshRequest = null })
  return refreshRequest
}
