import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import {
  createMovingItem,
  deleteMovingItem,
  fetchMovingInventory,
  importOwnedFurniture,
  setMovingItemIncluded,
  updateMovingItem,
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

describe('이삿짐 품목 변경 API', () => {
  const request = {
    kind: 'BOX' as const, name: '책 박스', roomId: null, quantity: 3, widthMm: 400.5, depthMm: null, heightMm: null,
  }

  it('추가·수정·삭제는 최신 목록을 돌려받는다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond({ projectId: 7 }))
    await createMovingItem(7, request)
    expect(apiClient.post).toHaveBeenCalledWith('/projects/7/moving-items', request, csrf)

    vi.mocked(apiClient.put).mockResolvedValue(respond({ projectId: 7 }))
    await updateMovingItem(7, 41, request)
    expect(apiClient.put).toHaveBeenCalledWith('/projects/7/moving-items/41', request, csrf)

    vi.mocked(apiClient.delete).mockResolvedValue(respond({ projectId: 7 }))
    await expect(deleteMovingItem(7, 41)).resolves.toEqual({ projectId: 7 })
    expect(apiClient.delete).toHaveBeenCalledWith('/projects/7/moving-items/41', csrf)
  })
})
