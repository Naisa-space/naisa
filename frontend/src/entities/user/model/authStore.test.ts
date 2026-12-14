import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { ApiClientError } from '@/shared/api'

const authApi = vi.hoisted(() => ({
  clearAccessToken: vi.fn(),
  ensureAccessToken: vi.fn(),
  exchangeLoginToken: vi.fn(),
}))
const getCurrentUser = vi.hoisted(() => vi.fn())

vi.mock('@/shared/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/shared/api')>()),
  ...authApi,
}))
vi.mock('../api/userApi', () => ({ getCurrentUser }))

import { useAuthStore } from './authStore'

describe('authStore OAuth callback', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('keeps a communication failure on the retryable error path', async () => {
    authApi.exchangeLoginToken.mockRejectedValue(new ApiClientError('NETWORK_ERROR', 'temporary'))

    await expect(useAuthStore().completeLogin()).resolves.toBe('error')
    expect(authApi.ensureAccessToken).not.toHaveBeenCalled()
  })

  it('uses anonymous only when exchange and refresh are both rejected by authentication', async () => {
    authApi.exchangeLoginToken.mockRejectedValue(new ApiClientError('COMMON_401', 'missing', 401))
    authApi.ensureAccessToken.mockRejectedValue(new ApiClientError('COMMON_401', 'missing', 401))

    await expect(useAuthStore().completeLogin()).resolves.toBe('anonymous')
  })
})
