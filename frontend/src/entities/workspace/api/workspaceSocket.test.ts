import { describe, expect, it, vi } from 'vitest'

const ensureAccessToken = vi.hoisted(() => vi.fn())
vi.mock('@/shared/api', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/shared/api')>()),
  ensureAccessToken,
}))

import { ApiClientError } from '@/shared/api'

import { openWorkspaceSocket } from './workspaceSocket'

describe('openWorkspaceSocket', () => {
  it.each([
    [new ApiClientError('COMMON_401', 'expired', 401), 1008],
    [new ApiClientError('NETWORK_ERROR', 'temporary'), 1006],
  ])('distinguishes authentication rejection from a temporary connection failure', async (error, code) => {
    ensureAccessToken.mockRejectedValueOnce(error)
    const closed = vi.fn()

    openWorkspaceSocket('1', { message: vi.fn(), closed })

    await vi.waitFor(() => expect(closed).toHaveBeenCalledWith(code))
  })
})
