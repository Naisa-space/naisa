import { afterEach, describe, expect, it, vi } from 'vitest'

import { ApiClientError } from './types'
import {
  authClient,
  clearAccessToken,
  ensureAccessToken,
  getAccessToken,
  getAuthGeneration,
} from './authSession'

function accessToken(subject = '1'): string {
  const payload = Buffer.from(JSON.stringify({ sub: subject })).toString('base64url')
  return `header.${payload}.signature`
}

describe('authSession', () => {
  afterEach(() => {
    vi.restoreAllMocks()
    clearAccessToken()
  })

  it('does not restore an access token from a refresh response delayed past logout', async () => {
    vi.spyOn(authClient, 'get').mockResolvedValue({ data: { data: { token: 'csrf' } } })
    let resolveRefresh!: (value: unknown) => void
    vi.spyOn(authClient, 'post').mockImplementation(
      () => new Promise((resolve) => { resolveRefresh = resolve }),
    )

    const pending = ensureAccessToken(true)
    await vi.waitFor(() => expect(resolveRefresh).toBeTypeOf('function'))
    clearAccessToken()
    resolveRefresh({ data: { data: { accessToken: accessToken(), tokenType: 'Bearer', expiresIn: 180 } } })

    await expect(pending).rejects.toMatchObject({ code: 'AUTH_SESSION_CHANGED', status: 401 })
    expect(getAccessToken()).toBeNull()
  })

  it('preserves a temporary refresh failure without converting it to an authentication rejection', async () => {
    vi.spyOn(authClient, 'get').mockRejectedValue(
      new ApiClientError('NETWORK_TIMEOUT', 'timeout'),
    )

    await expect(ensureAccessToken(true)).rejects.toMatchObject({
      code: 'NETWORK_TIMEOUT',
      status: undefined,
    })
  })

  it('changes the session generation when the authenticated subject changes', async () => {
    vi.spyOn(authClient, 'get').mockResolvedValue({ data: { data: { token: 'csrf' } } })
    vi.spyOn(authClient, 'post')
      .mockResolvedValueOnce({
        data: { data: { accessToken: accessToken('1'), tokenType: 'Bearer', expiresIn: 180 } },
      })
      .mockResolvedValueOnce({
        data: { data: { accessToken: accessToken('2'), tokenType: 'Bearer', expiresIn: 180 } },
      })
    const initialGeneration = getAuthGeneration()

    await ensureAccessToken(true)
    const firstUserGeneration = getAuthGeneration()
    await ensureAccessToken(true)

    expect(firstUserGeneration).toBe(initialGeneration + 1)
    expect(getAuthGeneration()).toBe(firstUserGeneration + 1)
  })
})
