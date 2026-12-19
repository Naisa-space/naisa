import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import {
  cancelQuoteRequest,
  fetchQuoteDraft,
  fetchQuoteRequests,
  publishQuoteRequest,
  reRequestQuote,
  saveQuoteDraft,
  startQuoteRequest,
} from './quoteRequestApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }

beforeEach(() => vi.clearAllMocks())

describe('견적 요청 API', () => {
  it('프로젝트 경로로 조회한다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond(null))
    await fetchQuoteRequests(7)
    expect(apiClient.get).toHaveBeenCalledWith('/projects/7/quote-requests')
    await expect(fetchQuoteDraft(7)).resolves.toBeNull()
    expect(apiClient.get).toHaveBeenLastCalledWith('/projects/7/quote-requests/draft')
  })

  it('시작·저장·게시·취소·재요청은 CSRF와 createKey를 보낸다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond({ id: 3 }))
    vi.mocked(apiClient.put).mockResolvedValue(respond({ id: 3 }))
    await startQuoteRequest(7, 'key-1')
    expect(apiClient.post).toHaveBeenCalledWith('/projects/7/quote-requests', { createKey: 'key-1' }, csrf)
    await saveQuoteDraft(7, 3, { memo: '피아노' })
    expect(apiClient.put).toHaveBeenCalledWith('/projects/7/quote-requests/3', { memo: '피아노' }, csrf)
    await publishQuoteRequest(7, 3)
    expect(apiClient.post).toHaveBeenLastCalledWith('/projects/7/quote-requests/3/publish', null, csrf)
    await cancelQuoteRequest(7, 3, '조건 변경')
    expect(apiClient.post).toHaveBeenLastCalledWith('/projects/7/quote-requests/3/cancel', { reason: '조건 변경' }, csrf)
    await reRequestQuote(7, 3, 'key-2')
    expect(apiClient.post).toHaveBeenLastCalledWith('/projects/7/quote-requests/3/re-request', { createKey: 'key-2' }, csrf)
  })
})
