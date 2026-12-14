import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import {
  fetchLatestLayoutShare,
  fetchPublicLayoutShare,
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
afterEach(() => vi.unstubAllGlobals())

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

  it('공개 조회는 쿠키와 인증 헤더 없이 요청한다', async () => {
    const payload = {
      version: { id: 1, versionNo: 2, createdAt: '2026-12-14T00:00:00' },
      expiresAt: '2026-12-21T00:00:00',
      coordinateSystem: {
        origin: 'TOP_LEFT',
        positiveX: 'RIGHT',
        positiveZ: 'DOWN',
        unit: 'MM',
        rotation: 'CLOCKWISE',
      },
      pages: [],
      guides: [],
    }
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ success: true, data: payload }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    )
    vi.stubGlobal('fetch', fetchMock)

    await expect(fetchPublicLayoutShare('token/value')).resolves.toEqual(payload)
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/public/layout-shares/token%2Fvalue',
      expect.objectContaining({
        method: 'GET',
        credentials: 'omit',
        cache: 'no-store',
        referrerPolicy: 'no-referrer',
        headers: { Accept: 'application/json' },
      }),
    )
    expect(fetchMock.mock.calls[0]?.[1]?.headers).not.toHaveProperty('Authorization')
    expect(fetchMock.mock.calls[0]?.[1]?.headers).not.toHaveProperty('Cookie')
  })

  it('공개 조회 오류 계약을 ApiClientError로 유지한다', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            success: false,
            error: { code: 'SHARE_REVOKED', message: '공유 링크가 폐기되었습니다.' },
          }),
          { status: 410, headers: { 'Content-Type': 'application/json' } },
        ),
      ),
    )

    await expect(fetchPublicLayoutShare('revoked')).rejects.toMatchObject({
      code: 'SHARE_REVOKED',
      status: 410,
    })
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
