/** 계약: docs/07_API_SPEC.md `12단계 이삿짐 목록·예상 부피 계약` */
export type MovingItemSource = 'OWNED_FURNITURE' | 'MANUAL'
export type MovingItemKind = 'FURNITURE' | 'BOX' | 'OTHER'

/** 방을 확인할 수 없는 품목의 방 키 */
export const UNCLASSIFIED_ROOM_KEY = 'UNCLASSIFIED'

/**
 * 서버 집계. `totalVolumeM3`에는 이사 대상이고 세 치수가 모두 있는 품목만 들어 있다.
 * 값은 반올림하지 않은 m³이며 표시할 때만 반올림한다.
 */
export interface MovingSummary {
  itemCount: number
  includedCount: number
  excludedCount: number
  /** 이사 대상이지만 치수가 없어 부피에서 빠진 품목 수 */
  unestimatedCount: number
  includedQuantity: number
  totalVolumeM3: number
}

export interface MovingKindGroup {
  kind: MovingItemKind
  summary: MovingSummary
}

export interface MovingRoomGroup {
  /** 방 ID 또는 `UNCLASSIFIED` */
  roomKey: string
  roomId: string | null
  roomName: string
  unclassified: boolean
  /** 지금 워크스페이스에 있는 방이면 true. 품목을 이 방으로 옮길 수 있다. */
  available: boolean
  summary: MovingSummary
  kinds: MovingKindGroup[]
}

export interface MovingItem {
  id: number
  source: MovingItemSource
  sourceFurnitureId: string | null
  sourceFurnitureKind: string | null
  kind: MovingItemKind
  name: string
  roomKey: string
  roomId: string | null
  roomName: string
  quantity: number
  /** mm */
  widthMm: number | null
  depthMm: number | null
  heightMm: number | null
  included: boolean
  volumeEstimated: boolean
  /** 품목 부피(m³, 수량 포함). 치수가 하나라도 없으면 null */
  volumeM3: number | null
  /** 시간대 표시 없는 UTC */
  createdAt: string
  updatedAt: string
}

export interface MovingInventory {
  projectId: number
  /** OWNER·EDITOR면 true. VIEWER는 조회만 할 수 있다. */
  editable: boolean
  units: { dimension: 'MM'; volume: 'M3' }
  summary: MovingSummary
  rooms: MovingRoomGroup[]
  kinds: MovingKindGroup[]
  items: MovingItem[]
}

export interface MovingImportResult {
  /** 이번 요청에서 새로 만든 품목 수. 이미 있거나 삭제한 원본은 세지 않는다. */
  createdCount: number
  inventory: MovingInventory
}
