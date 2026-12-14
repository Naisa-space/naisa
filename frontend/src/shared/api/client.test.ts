import axios from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const auth = vi.hoisted(() => ({
  clearAccessToken: vi.fn(),
  ensureAccessToken: vi.fn(),
  getAccessToken: vi.fn<() => string | null>(),
  getAccessTokenSubject: vi.fn<() => string | null>(),
  getAuthGeneration: vi.fn<() => number>(),
}))

vi.mock('./authSession', () => auth)

import { apiClient } from './client'
import { ApiClientError } from './types'

function rejection(status: number, config = { headers: new axios.AxiosHeaders(), url: '/projects', method: 'post' }) {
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
    apiClient.defaults.adapter = vi.fn((config) => Promise.reject(rejection(401, config)))
    auth.ensureAccessToken.mockRejectedValue(new ApiClientError('NETWORK_TIMEOUT', 'timeout'))

    await expect(apiClient.post('/projects', { name: 'kept' })).rejects.toMatchObject({
      code: 'NETWORK_TIMEOUT',
    })
    expect(auth.clearAccessToken).not.toHaveBeenCalled()
  })

  it('does not replay a request when refresh changes the authenticated user', async () => {
    const adapter = vi.fn((config) => Promise.reject(rejection(401, config)))
    apiClient.defaults.adapter = adapter
    auth.ensureAccessToken.mockImplementation(async () => {
      auth.getAccessTokenSubject.mockReturnValue('2')
      auth.getAuthGeneration.mockReturnValue(2)
      return 'new-user-token'
    })

    await expect(apiClient.post('/projects', { name: 'must-not-move' })).rejects.toMatchObject({
      code: 'AUTH_SESSION_CHANGED',
      status: 401,
    })
    expect(adapter).toHaveBeenCalledTimes(1)
    expect(auth.clearAccessToken).not.toHaveBeenCalled()
  })

  it('does not refresh or replay when the session changed while the original request was pending', async () => {
    const adapter = vi.fn(async (config) => {
      auth.getAccessTokenSubject.mockReturnValue('2')
      auth.getAuthGeneration.mockReturnValue(2)
      throw rejection(401, config)
    })
    apiClient.defaults.adapter = adapter

    await expect(apiClient.post('/projects', { name: 'must-stay-with-user-1' })).rejects.toMatchObject({
      code: 'AUTH_SESSION_CHANGED',
      status: 401,
    })
    expect(auth.ensureAccessToken).not.toHaveBeenCalled()
    expect(adapter).toHaveBeenCalledTimes(1)
    expect(auth.clearAccessToken).not.toHaveBeenCalled()
  })
})
