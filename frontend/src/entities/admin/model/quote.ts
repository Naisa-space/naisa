/** 계약: docs/07_API_SPEC.md `21단계 관리자 견적·매칭 운영 관리 계약`. 시각은 시간대 표시 없는 UTC다. */
import type { OfferState } from '@/entities/quote-offer'
import type { PreferredTime, QuoteRequestStatus, QuoteSiteCondition } from '@/entities/quote-request'

/** 관리자 목록의 공통 조건. from·to는 한국 날짜(yyyy-MM-dd)이고 양 끝을 포함한다. */
export interface AdminListQuery {
  companyId?: number
  q?: string
  from?: string
  to?: string
  page?: number
  size?: number
}

/** 관리자에게는 한 번이라도 게시된 요청만 보인다. */
export type AdminQuoteStatus = Exclude<QuoteRequestStatus, 'DRAFT'>

export interface AdminQuoteRequest {
  id: number
  status: AdminQuoteStatus
  fromRegion: string
  toRegion: string
  moveDate: string
  preferredTime: PreferredTime
  moveType: string
  /** 만료·철회한 견적도 센다 */
  offerCount: number
  publishedAt: string
  closesAt: string
  cancelledAt: string | null
}

export interface AdminQuoteOffer {
  id: number
  requestId: number
  companyId: number
  companyName: string
  state: OfferState
  revision: number
  totalWon: number
  validUntil: string
  submittedAt: string
  updatedAt: string
  withdrawnAt: string | null
}

export interface AdminQuoteDetail {
  id: number
  status: AdminQuoteStatus
  previousRequestId: number | null
  fromRegion: string
  toRegion: string
  originCondition: QuoteSiteCondition
  destinationCondition: QuoteSiteCondition
  schedule: { moveDate: string; preferredTime: PreferredTime }
  services: { moveType: string; serviceOptions: string[] }
  includeInventory: boolean
  attachLayout: boolean
  publishedAt: string
  closesAt: string
  cancelledAt: string | null
  offers: AdminQuoteOffer[]
}
