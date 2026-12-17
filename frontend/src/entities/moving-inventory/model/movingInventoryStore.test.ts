import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { ApiClientError } from '@/shared/api'

import { fetchMovingInventory } from '../api/movingInventoryApi'
import { useMovingInventoryStore } from './movingInventoryStore'
import type { MovingInventory } from './types'

vi.mock('../api/movingInventoryApi', () => ({ fetchMovingInventory: vi.fn() }))

const summary = {
  itemCount: 0, includedCount: 0, excludedCount: 0, unestimatedCount: 0, includedQuantity: 0, totalVolumeM3: 0,
}
const inventory = (projectId: number, totalVolumeM3 = 0): MovingInventory => ({
  projectId,
  editable: true,
  units: { dimension: 'MM', volume: 'M3' },
  summary: { ...summary, totalVolumeM3 },
  rooms: [],
  kinds: [],
  items: [],
})

describe('이삿짐 목록 상태', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.resetAllMocks()
  })

  it('서버 목록과 집계를 그대로 보관한다', async () => {
    vi.mocked(fetchMovingInventory).mockResolvedValue(inventory(7, 1.296))
    const store = useMovingInventoryStore()
    await store.load(7)
    expect(fetchMovingInventory).toHaveBeenCalledWith(7)
    expect(store.status).toBe('ready')
    expect(store.inventory?.summary.totalVolumeM3).toBe(1.296)
  })

  it('실패하면 오류 코드를 남긴다', async () => {
    vi.mocked(fetchMovingInventory).mockRejectedValue(new ApiClientError('PROJECT_403', '권한 없음', 403))
    const store = useMovingInventoryStore()
    await store.load(7)
    expect(store.status).toBe('error')
    expect(store.errorCode).toBe('PROJECT_403')
  })

  it('늦게 도착한 이전 조회가 최신 변경 결과를 덮지 않는다', async () => {
    let resolveSlow: (value: MovingInventory) => void = () => undefined
    vi.mocked(fetchMovingInventory).mockReturnValue(new Promise((resolve) => (resolveSlow = resolve)))
    const store = useMovingInventoryStore()
    const loading = store.load(7)
    store.apply(inventory(7, 2))
    resolveSlow(inventory(7, 1))
    await loading
    expect(store.inventory?.summary.totalVolumeM3).toBe(2)
  })

  it('다른 프로젝트의 결과는 반영하지 않는다', async () => {
    vi.mocked(fetchMovingInventory).mockResolvedValue(inventory(7))
    const store = useMovingInventoryStore()
    await store.load(7)
    store.apply(inventory(8, 5))
    expect(store.inventory?.projectId).toBe(7)
  })
})
