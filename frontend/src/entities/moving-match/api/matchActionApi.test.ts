import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import { runMatchAction } from './matchActionApi'

vi.mock('@/shared/api', () => ({ apiClient: { post: vi.fn() }, getCsrfToken: vi.fn(async () => 'csrf-token') }))
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }
beforeEach(() => {
  vi.clearAllMocks()
  vi.mocked(apiClient.post).mockResolvedValue({ data: { data: {} } })
})

describe('매칭 동작 API', () => {
  it('요청자와 업체의 경로를 나눈다', async () => {
    await runMatchAction({ id: 4, projectId: 1 }, 'CANCEL_SELECTION')
    expect(apiClient.post).toHaveBeenLastCalledWith('/projects/1/matches/4/cancel-selection', {}, csrf)
    await runMatchAction({ id: 4, projectId: null }, 'REJECT_CANCEL', '일정 확정')
    expect(apiClient.post).toHaveBeenLastCalledWith('/partner/matches/4/cancel-request/reject', { reason: '일정 확정' }, csrf)
  })
})
