import { beforeEach, expect, it, vi } from 'vitest'
import { ApiClientError } from '@/shared/api/types'

import { submitInquiry, trySubmitInquiry } from './inquiry'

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

const draft = { category: 'QUESTION' as const, title: ' 질문 ', content: ' 내용 ', email: ' ' }

it('posts a trimmed inquiry with CSRF and leaves out an empty email', async () => {
  await submitInquiry(draft)
  expect(mocks.post).toHaveBeenCalledWith('/inquiries', { category: 'QUESTION', title: '질문', content: '내용' }, {
    headers: { 'X-XSRF-TOKEN': 'csrf' },
  })
  await submitInquiry({ ...draft, email: 'me@example.com' })
  expect(mocks.post).toHaveBeenLastCalledWith('/inquiries', expect.objectContaining({ email: 'me@example.com' }), expect.anything())
})

it('maps failures to form results', async () => {
  mocks.post.mockResolvedValueOnce({})
  expect(await trySubmitInquiry(draft)).toBe('ok')
  mocks.post.mockRejectedValueOnce(new ApiClientError('INQUIRY_429', 'limit', 429))
  expect(await trySubmitInquiry(draft)).toBe('limited')
  mocks.post.mockRejectedValueOnce(new Error('network'))
  expect(await trySubmitInquiry(draft)).toBe('failed')
})
