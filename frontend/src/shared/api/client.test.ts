import axios from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const auth = vi.hoisted(() => ({
  clearAccessToken: vi.fn(),
  ensureAccessToken: vi.fn(),
  getAuthGeneration: vi.fn<() => number>(),
  getAccessToken: vi.fn<() => string | null>(),
  getAccessTokenSubject: vi.fn<() => string | null>(),
}))

vi.mock('./authSession', () => auth)

import { apiClient } from './client'
import { ApiClientError } from './types'

function rejection(status: number) {
  const config = { headers: new axios.AxiosHeaders(), url: '/projects', method: 'post' }
  const response = {
    status,
    data: { success: false, error: { code: `COMMON_${status}`, message: 'failed' } },
    headers: {},
    statusText: 'failed',
    config,
  }
  return new axios.AxiosError('failed', undefined, config, undefined, response)
}

describe('apiClient authentication retry', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    auth.getAccessToken.mockReturnValue('expired')
    auth.getAccessTokenSubject.mockReturnValue('1')
    auth.getAuthGeneration.mockReturnValue(1)
  })

  it('propagates a temporary refresh failure and keeps the local authentication state', async () => {
    apiClient.defaults.adapter = vi.fn().mockRejectedValue(rejection(401))
    auth.ensureAccessToken.mockRejectedValue(new ApiClientError('NETWORK_TIMEOUT', 'timeout'))

    await expect(apiClient.post('/projects', { name: 'kept' })).rejects.toMatchObject({
      code: 'NETWORK_TIMEOUT',
    })
    expect(auth.clearAccessToken).not.toHaveBeenCalled()
  })

  it('does not replay a request when refresh changes the authenticated user', async () => {
    const adapter = vi.fn().mockRejectedValue(rejection(401))
    apiClient.defaults.adapter = adapter
    auth.ensureAccessToken.mockImplementation(async () => {
      auth.getAccessTokenSubject.mockReturnValue('2')
      auth.getAuthGeneration.mockReturnValue(2)
      return 'new-user-token'
    })

    await expect(apiClient.post('/projects', { name: 'must-not-move' })).rejects.toMatchObject({
      code: 'AUTH_SUBJECT_CHANGED',
      status: 401,
    })
    expect(adapter).toHaveBeenCalledTimes(1)
    expect(auth.clearAccessToken).not.toHaveBeenCalled()
  })
})
