import { beforeEach, expect, it, vi } from 'vitest'
import { ApiClientError } from '@/shared/api/types'

import { loginWithPassword, signup, trySignup } from './localAccount'

const mocks = vi.hoisted(() => ({ post: vi.fn(), csrf: vi.fn() }))
vi.mock('@/shared/api', async () => ({
  apiClient: { post: mocks.post },
  getCsrfToken: mocks.csrf,
  ApiClientError: (await import('@/shared/api/types')).ApiClientError,
}))
beforeEach(() => {
  vi.resetAllMocks()
  mocks.csrf.mockResolvedValue('csrf')
})

it('signs up with CSRF header', async () => {
  const password = crypto.randomUUID()
  await signup('naisa01', password)
  expect(mocks.post).toHaveBeenCalledWith('/auth/signup', { loginId: 'naisa01', password }, {
    headers: { 'X-XSRF-TOKEN': 'csrf' },
  })
})

it('logs in with CSRF header', async () => {
  const password = crypto.randomUUID()
  await loginWithPassword('naisa01', password)
  expect(mocks.post).toHaveBeenCalledWith('/auth/login', { loginId: 'naisa01', password }, {
    headers: { 'X-XSRF-TOKEN': 'csrf' },
  })
})

it('maps signup failures to form results', async () => {
  mocks.post.mockResolvedValueOnce({})
  expect(await trySignup('naisa01', 'abc12345!')).toBe('ok')
  mocks.post.mockRejectedValueOnce(new ApiClientError('USER_LOGIN_ID_409', 'taken', 409))
  expect(await trySignup('naisa01', 'abc12345!')).toBe('taken')
  mocks.post.mockRejectedValueOnce(new Error('network'))
  expect(await trySignup('naisa01', 'abc12345!')).toBe('failed')
})
