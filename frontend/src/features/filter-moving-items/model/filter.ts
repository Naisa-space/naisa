import {
  type MovingInventory,
  type MovingItem,
  type MovingItemKind,
  type MovingSummary,
  movingKindLabels,
} from '@/entities/moving-inventory'

export const ALL = 'ALL'

/** 방 필터는 방 키(방 ID 또는 `UNCLASSIFIED`), 종류 필터는 품목 종류다. */
export interface MovingFilter {
  roomKey: string
  kind: MovingItemKind | typeof ALL
}

const KINDS: readonly MovingItemKind[] = ['FURNITURE', 'BOX', 'OTHER']

/** 주소의 값이 이상하면 전체로 되돌린다. */
export function filterFromQuery(room: unknown, kind: unknown): MovingFilter {
  return {
    roomKey: typeof room === 'string' && room ? room : ALL,
    kind: typeof kind === 'string' && (KINDS as readonly string[]).includes(kind) ? (kind as MovingItemKind) : ALL,
  }
}

export const isFiltered = (filter: MovingFilter) => filter.roomKey !== ALL || filter.kind !== ALL

export function filterItems(items: readonly MovingItem[], filter: MovingFilter): MovingItem[] {
  return items.filter(
    (item) =>
      (filter.roomKey === ALL || item.roomKey === filter.roomKey)
      && (filter.kind === ALL || item.kind === filter.kind),
  )
}

/**
 * 선택 범위의 서버 집계. 화면에서 부피를 다시 더하지 않고 서버가 계산한 전체·방·종류·방×종류 값을 고른다.
 * 없는 방을 고르면 null이다.
 */
export function scopeSummary(inventory: MovingInventory, filter: MovingFilter): MovingSummary | null {
  if (filter.roomKey === ALL) {
    if (filter.kind === ALL) return inventory.summary
    return inventory.kinds.find((group) => group.kind === filter.kind)?.summary ?? null
  }
  const room = inventory.rooms.find((group) => group.roomKey === filter.roomKey)
  if (!room) return null
  if (filter.kind === ALL) return room.summary
  return room.kinds.find((group) => group.kind === filter.kind)?.summary ?? null
}

/** 예: `거실 · 박스`. 필터가 없으면 `전체` */
export function describeFilter(inventory: MovingInventory, filter: MovingFilter): string {
  const parts: string[] = []
  if (filter.roomKey !== ALL) {
    parts.push(inventory.rooms.find((room) => room.roomKey === filter.roomKey)?.roomName ?? '알 수 없는 방')
  }
  if (filter.kind !== ALL) parts.push(movingKindLabels[filter.kind])
  return parts.length > 0 ? parts.join(' · ') : '전체'
}
