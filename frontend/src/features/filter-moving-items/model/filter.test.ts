import { describe, expect, it } from 'vitest'

import type { MovingInventory, MovingItem, MovingSummary } from '@/entities/moving-inventory'

import { describeFilter, filterFromQuery, filterItems, isFiltered, scopeSummary } from './filter'

const summary = (totalVolumeM3: number): MovingSummary => ({
  itemCount: 1, includedCount: 1, excludedCount: 0, unestimatedCount: 0, includedQuantity: 1, totalVolumeM3,
})
const kinds = (furniture: number, box: number, other: number) => [
  { kind: 'FURNITURE' as const, summary: summary(furniture) },
  { kind: 'BOX' as const, summary: summary(box) },
  { kind: 'OTHER' as const, summary: summary(other) },
]
const item = (id: number, roomKey: string, kind: MovingItem['kind']): MovingItem => ({
  id, source: 'MANUAL', sourceFurnitureId: null, sourceFurnitureKind: null, kind, name: `품목 ${id}`,
  roomKey, roomId: roomKey === 'UNCLASSIFIED' ? null : roomKey, roomName: roomKey, quantity: 1,
  widthMm: null, depthMm: null, heightMm: null, included: true, volumeEstimated: false, volumeM3: null,
  createdAt: '', updatedAt: '',
})

const inventory: MovingInventory = {
  projectId: 7,
  editable: true,
  units: { dimension: 'MM', volume: 'M3' },
  summary: summary(10),
  kinds: kinds(6, 3, 1),
  rooms: [
    { roomKey: 'living', roomId: 'living', roomName: '거실', unclassified: false, available: true,
      summary: summary(7), kinds: kinds(5, 2, 0) },
    { roomKey: 'UNCLASSIFIED', roomId: null, roomName: '미분류', unclassified: true, available: false,
      summary: summary(3), kinds: kinds(1, 1, 1) },
  ],
  items: [item(1, 'living', 'FURNITURE'), item(2, 'living', 'BOX'), item(3, 'UNCLASSIFIED', 'OTHER')],
}

describe('이삿짐 필터', () => {
  it('방·종류 조합에 맞는 품목만 남긴다', () => {
    expect(filterItems(inventory.items, { roomKey: 'ALL', kind: 'ALL' })).toHaveLength(3)
    expect(filterItems(inventory.items, { roomKey: 'living', kind: 'ALL' }).map(({ id }) => id)).toEqual([1, 2])
    expect(filterItems(inventory.items, { roomKey: 'UNCLASSIFIED', kind: 'ALL' }).map(({ id }) => id)).toEqual([3])
    expect(filterItems(inventory.items, { roomKey: 'living', kind: 'BOX' }).map(({ id }) => id)).toEqual([2])
  })

  it('선택 범위의 요약은 서버가 계산한 집계를 그대로 쓴다', () => {
    expect(scopeSummary(inventory, { roomKey: 'ALL', kind: 'ALL' })?.totalVolumeM3).toBe(10)
    expect(scopeSummary(inventory, { roomKey: 'ALL', kind: 'BOX' })?.totalVolumeM3).toBe(3)
    expect(scopeSummary(inventory, { roomKey: 'living', kind: 'ALL' })?.totalVolumeM3).toBe(7)
    expect(scopeSummary(inventory, { roomKey: 'living', kind: 'FURNITURE' })?.totalVolumeM3).toBe(5)
    expect(scopeSummary(inventory, { roomKey: 'UNCLASSIFIED', kind: 'OTHER' })?.totalVolumeM3).toBe(1)
    expect(scopeSummary(inventory, { roomKey: 'gone', kind: 'ALL' })).toBeNull()
  })

  it('주소 값을 안전하게 읽고 범위 이름을 만든다', () => {
    expect(filterFromQuery('living', 'BOX')).toEqual({ roomKey: 'living', kind: 'BOX' })
    expect(filterFromQuery(undefined, 'CAR')).toEqual({ roomKey: 'ALL', kind: 'ALL' })
    expect(isFiltered({ roomKey: 'ALL', kind: 'ALL' })).toBe(false)
    expect(describeFilter(inventory, { roomKey: 'UNCLASSIFIED', kind: 'BOX' })).toBe('미분류 · 박스')
    expect(describeFilter(inventory, { roomKey: 'ALL', kind: 'ALL' })).toBe('전체')
  })
})
