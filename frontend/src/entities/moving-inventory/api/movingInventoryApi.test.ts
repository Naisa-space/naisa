import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import {
  fetchMovingInventory,
  importOwnedFurniture,
  setMovingItemIncluded,
} from './movingInventoryApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn(), patch: vi.fn(), delete: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }

beforeEach(() => vi.clearAllMocks())

describe('이삿짐 API', () => {
  it('목록을 프로젝트 경로로 조회한다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond({ projectId: 7 }))
    await expect(fetchMovingInventory(7)).resolves.toEqual({ projectId: 7 })
    expect(apiClient.get).toHaveBeenCalledWith('/projects/7/moving-items')
  })

  it('보유 가구 가져오기와 포함 여부 변경은 CSRF 헤더를 보낸다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond({ createdCount: 2, inventory: { projectId: 7 } }))
    await expect(importOwnedFurniture(7)).resolves.toMatchObject({ createdCount: 2 })
    expect(apiClient.post).toHaveBeenCalledWith('/projects/7/moving-items/imports', null, csrf)

    vi.mocked(apiClient.patch).mockResolvedValue(respond({ projectId: 7 }))
    await setMovingItemIncluded(7, 41, false)
    expect(apiClient.patch).toHaveBeenCalledWith('/projects/7/moving-items/41/inclusion', { included: false }, csrf)
  })
})
