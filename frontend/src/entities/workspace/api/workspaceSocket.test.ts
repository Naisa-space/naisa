import { describe, expect, it, vi } from 'vitest'

const auth = vi.hoisted(() => ({
  ensureAccessToken: vi.fn(),
  getAccessTokenSubject: vi.fn(() => '1'),
}))
vi.mock('@/shared/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/shared/api')>()),
  ...auth,
}))

import { ApiClientError } from '@/shared/api'

import { openWorkspaceSocket } from './workspaceSocket'

describe('openWorkspaceSocket', () => {
  it.each([
    [new ApiClientError('COMMON_401', 'expired', 401), 1008],
    [new ApiClientError('NETWORK_ERROR', 'temporary'), 1006],
  ])('distinguishes authentication rejection from a temporary connection failure', async (error, code) => {
    auth.ensureAccessToken.mockRejectedValueOnce(error)
    const closed = vi.fn()

    openWorkspaceSocket('1', { authenticated: vi.fn(() => true), message: vi.fn(), closed })

    await vi.waitFor(() => expect(closed).toHaveBeenCalledWith(code))
  })
})
