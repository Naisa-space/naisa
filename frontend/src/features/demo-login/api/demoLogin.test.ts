import { beforeEach, expect, it, vi } from 'vitest'
import { isDemoLoginAvailable, loginDemo } from './demoLogin'

const mocks = vi.hoisted(() => ({ get: vi.fn(), post: vi.fn(), csrf: vi.fn() }))
vi.mock('@/shared/api', () => ({
  apiClient: { get: mocks.get, post: mocks.post }, getCsrfToken: mocks.csrf,
}))
beforeEach(() => { vi.resetAllMocks() })

it('hides the form when disabled or unavailable', async () => {
  mocks.get.mockRejectedValue(new Error('404'))
  expect(await isDemoLoginAvailable()).toBe(false)
  mocks.get.mockResolvedValue({ data: { data: true } })
  expect(await isDemoLoginAvailable()).toBe(true)
})

it('submits credentials with CSRF and no role', async () => {
  const password = crypto.randomUUID()
  mocks.csrf.mockResolvedValue('csrf')
  await loginDemo('demo-user', password)
  expect(mocks.post).toHaveBeenCalledWith('/auth/demo', { loginId: 'demo-user', password }, {
    headers: { 'X-XSRF-TOKEN': 'csrf' },
  })
})
