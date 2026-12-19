/** 계약: docs/07_API_SPEC.md `16단계 이사업체 견적 플랫폼 계약`. 금액은 원, 시각은 시간대 표시 없는 UTC다. */
import type { PublicLayoutPage } from '@/entities/layout-share'
import type { MovingInventory, MovingItemKind } from '@/entities/moving-inventory'
import type { PreferredTime, QuoteRequestStatus, QuoteSiteCondition } from '@/entities/quote-request'

/** 개별 견적의 상태. 요청의 모집 상태(QuoteRequestStatus)와 다른 값이다. */
export type OfferState = 'MATCHED' | 'VALID' | 'EXPIRED' | 'CLOSED' | 'WITHDRAWN'
export type VehicleSize = 'TON_1' | 'TON_2_5' | 'TON_3_5' | 'TON_5' | 'TON_8' | 'TON_11'

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

/** 업체가 견적을 낼 수 있는 신규 요청 한 줄. 지역은 시·도 코드까지만 온다. */
export interface PartnerRequestSummary {
  id: number
  fromRegion: string
  toRegion: string
  /** yyyy-MM-dd(KST) */
  moveDate: string
  preferredTime: PreferredTime
  moveType: string
  includeInventory: boolean
  attachLayout: boolean
  publishedAt: string
  closesAt: string
}

export interface PartnerRequestQuery {
  fromRegion?: string
  toRegion?: string
  moveDateFrom?: string
  moveDateTo?: string
  moveType?: string
  page?: number
  size?: number
}

export interface PartnerRequestDetail {
  id: number
  status: QuoteRequestStatus
  fromRegion: string
  toRegion: string
  originCondition: QuoteSiteCondition
  destinationCondition: QuoteSiteCondition
  schedule: { moveDate: string; preferredTime: PreferredTime }
  services: { moveType: string; serviceOptions: string[] }
  memo: string | null
  includeInventory: boolean
  attachLayout: boolean
  publishedAt: string
  closesAt: string
  /** 이미 낸 견적. 없으면 null */
  myOffer: { id: number; state: OfferState } | null
}

/** 게시 시점에 고정된 이삿짐 */
export interface PartnerRequestInventory {
  capturedAt: string
  units: MovingInventory['units']
  summary: { itemCount: number; totalQuantity: number; unestimatedCount: number; totalVolumeM3: number }
  items: Array<{
    kind: MovingItemKind
    name: string
    roomName: string
    quantity: number
    widthMm: number | null
    depthMm: number | null
    heightMm: number | null
    volumeM3: number | null
  }>
}

/** 게시 시점에 고정된 배치도. 페이지는 공개 배치도와 같은 형식이다. */
export interface PartnerRequestLayout {
  pinnedAt: string
  pageCount: number
  pages: PublicLayoutPage[]
}

export interface CostLine {
  name: string
  amountWon: number
}

export interface ConditionalCost extends CostLine {
  condition: string
}

/** 제출·수정 입력. totalWon은 화면에서 확인한 총액이며 서버 계산과 다르면 거절된다. */
export interface OfferInput {
  baseWon: number
  details: CostLine[]
  fixedExtras: CostLine[]
  totalWon: number
  conditionalExtras: ConditionalCost[]
  includedServices: string[]
  vehicleSize: VehicleSize
  vehicleCount: number
  crewCount: number
  /** yyyy-MM-dd(KST). 그날 끝까지 유효하다. */
  validUntilDate: string
}

export interface OfferRequestInfo {
  id: number
  status: QuoteRequestStatus
  fromRegion: string
  toRegion: string
  moveDate: string
  moveType: string
  closesAt: string
}

/** 견적의 금액과 조건. 업체 화면과 요청자 화면이 함께 쓴다. */
export interface OfferTermsView {
  baseWon: number
  details: CostLine[]
  fixedExtras: CostLine[]
  /** 기본 비용 + 상세 항목 + 확정 추가 비용. 조건부 추가 비용은 들어 있지 않다. */
  totalWon: number
  conditionalExtras: ConditionalCost[]
  includedServices: string[]
  transport: { vehicleSize: VehicleSize; vehicleCount: number; crewCount: number }
  validUntilDate: string
  validUntil: string
}

export interface PartnerOffer extends OfferTermsView {
  id: number
  request: OfferRequestInfo
  state: OfferState
  revision: number
  editable: boolean
  withdrawable: boolean
  submittedAt: string
  updatedAt: string
  withdrawnAt: string | null
  withdrawReason: string | null
}

export interface PartnerOfferSummary {
  id: number
  request: OfferRequestInfo
  state: OfferState
  revision: number
  totalWon: number
  validUntil: string
  submittedAt: string
  updatedAt: string
}

export interface PartnerOfferRevision {
  revision: number
  changeType: 'SUBMITTED' | 'UPDATED' | 'WITHDRAWN'
  totalWon: number
  createdAt: string
}
