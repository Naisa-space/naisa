import { defineStore } from 'pinia'
import { ref } from 'vue'

import { ApiClientError, clearAccessToken, ensureAccessToken, exchangeLoginToken } from '@/shared/api'

import { getCurrentUser, type CurrentUser } from '../api/userApi'

export type AuthStatus = 'unknown' | 'checking' | 'authenticated' | 'anonymous' | 'error'

export const useAuthStore = defineStore('auth', () => {
  const status = ref<AuthStatus>('unknown')
  const user = ref<CurrentUser | null>(null)
  let pendingCheck: Promise<AuthStatus> | null = null

  function checkAuth(force = false): Promise<AuthStatus> {
    if (pendingCheck) return pendingCheck
    if (!force && status.value !== 'unknown' && status.value !== 'error') return Promise.resolve(status.value)

    status.value = 'checking'
    pendingCheck = ensureAccessToken()
      .then(() => getCurrentUser())
      .then((currentUser) => {
        user.value = currentUser
        status.value = 'authenticated'
        return status.value
      })
      .catch((error: unknown) => {
        user.value = null
        status.value = error instanceof ApiClientError && error.status === 401 ? 'anonymous' : 'error'
        return status.value
      })
      .finally(() => { pendingCheck = null })
    return pendingCheck
  }

  function completeLogin(): Promise<AuthStatus> {
    if (pendingCheck) return pendingCheck
    status.value = 'checking'
    pendingCheck = exchangeLoginToken()
      .catch((error: unknown) => {
        if (error instanceof ApiClientError && error.status === 401) return ensureAccessToken(true)
        throw error
      })
      .then(() => getCurrentUser())
      .then((currentUser) => {
        user.value = currentUser
        status.value = 'authenticated'
        return status.value
      })
      .catch((error: unknown) => {
        user.value = null
        status.value = error instanceof ApiClientError && error.status === 401 ? 'anonymous' : 'error'
        return status.value
      })
      .finally(() => { pendingCheck = null })
    return pendingCheck
  }

  function setUser(currentUser: CurrentUser): void {
    user.value = currentUser
    status.value = 'authenticated'
  }

  function clearAuth(): void {
    clearAccessToken()
    user.value = null
    status.value = 'anonymous'
  }

  return { status, user, checkAuth, completeLogin, setUser, clearAuth }
})
