import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import {
  fetchLatestLayoutShare,
  issueLayoutShare,
  reissueLayoutShare,
  revokeLayoutShare,
} from './layoutShareApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), delete: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }

beforeEach(() => vi.clearAllMocks())

describe('배치도 공유 API', () => {
  it('최신 상태와 발급 계약을 사용한다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond(null))
    await expect(fetchLatestLayoutShare(7)).resolves.toBeNull()
    expect(apiClient.get).toHaveBeenCalledWith('/projects/7/layout-shares/latest')

    vi.mocked(apiClient.post).mockResolvedValue(respond({ id: 31, token: 'token', url: '/shared' }))
    await issueLayoutShare(7, 12, 7)
    expect(apiClient.post).toHaveBeenCalledWith(
      '/projects/7/layout-shares',
      { versionId: 12, expiresInDays: 7 },
      csrf,
    )
  })

  it('폐기와 재발급에 CSRF를 보낸다', async () => {
    vi.mocked(apiClient.delete).mockResolvedValue(respond())
    await revokeLayoutShare(7, 31)
    expect(apiClient.delete).toHaveBeenCalledWith('/projects/7/layout-shares/31', csrf)

    vi.mocked(apiClient.post).mockResolvedValue(respond({ id: 32 }))
    await reissueLayoutShare(7, 31, 3)
    expect(apiClient.post).toHaveBeenCalledWith(
      '/projects/7/layout-shares/31/reissue',
      { expiresInDays: 3 },
      csrf,
    )
  })
})
