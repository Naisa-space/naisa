import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import { fetchServerVersion, fromServerTime, saveServerVersion } from './versionApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn() },
  getCsrfToken: vi.fn(async () => 'token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const csrf = { headers: { 'X-XSRF-TOKEN': 'token' } }
const version = {
  id: 12,
  versionNo: 3,
  name: null,
  throughSeq: 40,
  pageCount: 2,
  savedBy: { id: 1, displayName: '소유자' },
  createdAt: '2026-12-11T06:44:33.1',
}

beforeEach(() => vi.clearAllMocks())

describe('버전 기록 API', () => {
  it('시간대 없는 서버 시각은 UTC로 읽어 브라우저 버전과 같은 형식으로 맞춘다', () => {
    expect(fromServerTime('2026-12-11T06:44:33')).toBe('2026-12-11T06:44:33.000Z')
    expect(fromServerTime('2026-12-11T06:44:33.1')).toBe('2026-12-11T06:44:33.100Z')
    expect(fromServerTime('2026-12-11T15:44:33+09:00')).toBe('2026-12-11T06:44:33.000Z')
  })

  it('이름이 없으면 빈 본문으로 자동 버전을 남긴다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond(version))
    await expect(saveServerVersion('7')).resolves.toEqual({
      id: '12',
      workspaceId: '7',
      name: '',
      createdAt: '2026-12-11T06:44:33.100Z',
      pageCount: 2,
      savedBy: '소유자',
    })
    expect(apiClient.post).toHaveBeenCalledWith('/projects/7/versions', {}, csrf)

    await saveServerVersion('7', '소파 큰 안')
    expect(apiClient.post).toHaveBeenLastCalledWith(
      '/projects/7/versions',
      { name: '소파 큰 안' },
      csrf,
    )
  })

  it('버전 하나를 열 때 페이지를 받는다', async () => {
    const pages = [{ id: 'p1' }]
    vi.mocked(apiClient.get).mockResolvedValue(respond({ version, pages }))
    await expect(fetchServerVersion('7', '12')).resolves.toMatchObject({ id: '12', pages })
    expect(apiClient.get).toHaveBeenCalledWith('/projects/7/versions/12')
  })
})
