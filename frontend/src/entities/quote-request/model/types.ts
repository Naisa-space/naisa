/** 계약: docs/07_API_SPEC.md `15단계 사용자 이사 견적 요청 계약` */
import type { MovingInventory } from '@/entities/moving-inventory'

export type QuoteRequestStatus = 'DRAFT' | 'OPEN' | 'CLOSED' | 'MATCHED' | 'CANCELLED'
export type PreferredTime = 'MORNING' | 'AFTERNOON' | 'FLEXIBLE'
export type ParkingCondition = 'AVAILABLE' | 'LIMITED' | 'UNAVAILABLE'
export type QuoteMissing =
  | 'ORIGIN_ADDRESS'
  | 'ORIGIN_REGION'
  | 'DESTINATION_ADDRESS'
  | 'DESTINATION_REGION'
  | 'ORIGIN_CONDITION'
  | 'DESTINATION_CONDITION'
  | 'MOVE_DATE'
  | 'PREFERRED_TIME'
  | 'MOVE_TYPE'

export interface QuoteLocation {
  postalCode: string | null
  address: string | null
  addressDetail: string | null
  /** 13단계 시·도 코드(SEOUL…). 업체 필터에 쓴다. */
  regionCode: string | null
}

export interface QuoteSiteCondition {
  /** 지하는 음수, 0층 없음 */
  floor: number | null
  elevator: boolean | null
  parking: ParkingCondition | null
}

export interface QuoteRequest {
  id: number
  projectId: number
  createdBy: number
  status: QuoteRequestStatus
  previousRequestId: number | null
  origin: QuoteLocation
  destination: QuoteLocation
  originCondition: QuoteSiteCondition
  destinationCondition: QuoteSiteCondition
  /** 날짜는 yyyy-MM-dd(KST) */
  schedule: { moveDate: string | null; preferredTime: PreferredTime | null }
  services: { moveType: string | null; serviceOptions: string[] }
  memo: string | null
  includeInventory: boolean
  attachLayout: boolean
  layoutVersionId: number | null
  missing: QuoteMissing[]
  /** 시간대 표시 없는 UTC */
  publishedAt: string | null
  closesAt: string | null
  cancelledAt: string | null
  cancelReason: string | null
  createdAt: string
  updatedAt: string
}

export interface QuoteRequestSummary {
  id: number
  status: QuoteRequestStatus
  moveDate: string | null
  fromRegion: string | null
  toRegion: string | null
  moveType: string | null
  previousRequestId: number | null
  publishedAt: string | null
  closesAt: string | null
  cancelledAt: string | null
  createdAt: string
  updatedAt: string
}

/** 임시 저장 입력. 보낸 항목만 바뀐다. */
export interface QuoteDraftInput {
  origin?: QuoteLocation
  destination?: QuoteLocation
  originCondition?: QuoteSiteCondition
  destinationCondition?: QuoteSiteCondition
  schedule?: { moveDate: string | null; preferredTime: PreferredTime | null }
  services?: { moveType: string | null; serviceOptions: string[] }
  attachments?: { includeInventory: boolean; attachLayout: boolean }
  memo?: string
}

/** 작성 중이면 현재 이삿짐(live), 게시 뒤에는 고정본. 이사 대상 품목만 담는다. */
export interface QuoteInventory {
  live: boolean
  capturedAt: string | null
  units: MovingInventory['units']
  summary: MovingInventory['summary']
  rooms: MovingInventory['rooms']
  items: MovingInventory['items']
}

export interface QuoteLayout {
  pinned: boolean
  versionId: number | null
  versionNo: number | null
  versionName: string | null
  pinnedAt: string | null
  pageCount: number
  pages: Array<{ id: string; name: string; rooms: Array<{ id: string; name: string }>; furniture: Array<{ id: string }> }>
}

export interface QuoteTargets {
  basis: 'ORIGIN_REGION'
  regionCode: string | null
  moveType: string | null
  count: number
  companies: Array<{ id: number; name: string }>
}
