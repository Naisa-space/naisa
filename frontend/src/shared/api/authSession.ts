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

type AuthChannelMessage =
  | { type: 'token'; accessToken: string; expiresAt: number; subject: string | null }
  | { type: 'clear' }

const REFRESH_LOCK = 'naisa-refresh-token'
const authChannel =
  typeof window !== 'undefined' && 'BroadcastChannel' in window
    ? new BroadcastChannel('naisa-auth-session')
    : null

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
let acceptBroadcastTokens = true

authClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => Promise.reject(toApiClientError(error)),
)

export function getAccessToken(): string | null {
  return accessToken
}

export function clearAccessToken(): void {
  clearLocalAccessToken()
  acceptBroadcastTokens = false
  authChannel?.postMessage({ type: 'clear' } satisfies AuthChannelMessage)
}

function clearLocalAccessToken(): void {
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

function remember(response: TokenResponse, broadcast = true): string {
  const subject = tokenSubject(response.accessToken)
  if (accessSubject !== subject) {
    generation += 1
    if (accessSubject !== null) {
      authChannel?.postMessage({ type: 'clear' } satisfies AuthChannelMessage)
    }
  }
  accessToken = response.accessToken
  expiresAt = Date.now() + response.expiresIn * 1_000
  accessSubject = subject
  acceptBroadcastTokens = true
  if (broadcast) {
    authChannel?.postMessage({
      type: 'token',
      accessToken,
      expiresAt,
      subject,
    } satisfies AuthChannelMessage)
  }
  return accessToken
}

authChannel?.addEventListener('message', ({ data }: MessageEvent<AuthChannelMessage>) => {
  if (data.type === 'clear') {
    clearLocalAccessToken()
    acceptBroadcastTokens = false
    return
  }
  if (!acceptBroadcastTokens || expiresAt >= data.expiresAt) return
  if (accessSubject !== null && accessSubject !== data.subject) {
    clearLocalAccessToken()
    acceptBroadcastTokens = false
    return
  }
  remember(
    {
      accessToken: data.accessToken,
      tokenType: 'Bearer',
      expiresIn: Math.max(0, Math.floor((data.expiresAt - Date.now()) / 1_000)),
    },
    false,
  )
})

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
  if (apiError.status === 401 && apiError.code !== 'AUTH_SESSION_CHANGED') clearAccessToken()
  throw apiError
}

export async function exchangeLoginToken(): Promise<string> {
  acceptBroadcastTokens = true
  if (refreshRequest) return refreshRequest
  refreshRequest = requestToken('/auth/exchange')
    .catch(clearIfRejected)
    .finally(() => { refreshRequest = null })
  return refreshRequest
}

/** 동시에 여러 요청이 만료되어도 Refresh Token은 한 번만 회전시킨다. */
export async function ensureAccessToken(force = false): Promise<string> {
  acceptBroadcastTokens = true
  if (!force && accessToken && expiresAt - Date.now() > 10_000) return accessToken
  if (refreshRequest) return refreshRequest
  const tokenAtStart = accessToken
  const refresh = async () => {
    const locks = typeof navigator === 'undefined' ? undefined : navigator.locks
    if (!locks) return requestToken('/auth/refresh')
    return locks.request(REFRESH_LOCK, async () => {
      if (!acceptBroadcastTokens) {
        throw new ApiClientError('AUTH_SESSION_CHANGED', '인증 상태가 변경되었습니다.', 401)
      }
      if (
        accessToken &&
        expiresAt - Date.now() > 10_000 &&
        (!force || accessToken !== tokenAtStart)
      ) {
        return accessToken
      }
      return requestToken('/auth/refresh')
    })
  }
  refreshRequest = refresh()
    .catch(clearIfRejected)
    .finally(() => { refreshRequest = null })
  return refreshRequest
}
