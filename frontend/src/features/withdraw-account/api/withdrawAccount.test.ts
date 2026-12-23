import { beforeEach, expect, it, vi } from 'vitest'
import { withdrawAccount } from './withdrawAccount'

const mocks = vi.hoisted(() => ({ post: vi.fn(), csrf: vi.fn() }))
vi.mock('@/shared/api', () => ({ apiClient: { post: mocks.post }, getCsrfToken: mocks.csrf }))
beforeEach(() => { vi.resetAllMocks(); mocks.csrf.mockResolvedValue('csrf') })

it('preserves the exact phrase and uses the authenticated me endpoint with CSRF', async () => {
  await withdrawAccount('나이사 탈퇴하겠습니다. ')
  expect(mocks.post).toHaveBeenCalledWith('/users/me/withdrawal', { confirmation: '나이사 탈퇴하겠습니다. ' }, {
    headers: { 'X-XSRF-TOKEN': 'csrf' },
  })
})

it('propagates failures so authentication is only cleared after confirmed success', async () => {
  mocks.post.mockRejectedValueOnce(new Error('failed'))
  await expect(withdrawAccount('나이사 탈퇴하겠습니다.')).rejects.toThrow('failed')
})
