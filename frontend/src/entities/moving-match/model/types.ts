/** 계약: docs/07_API_SPEC.md `18단계 이사업체 선택·매칭 계약`. 금액은 원, 시각은 시간대 표시 없는 UTC다. */
import type { CompanyRating } from '@/entities/company-review'
import type { OfferTermsView } from '@/entities/quote-offer'
import type { PreferredTime, QuoteSiteCondition } from '@/entities/quote-request'

export type MatchState =
  | 'PENDING'
  | 'CONFIRMED'
  | 'CANCEL_PENDING'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'EXPIRED'

/** 보는 사람이 지금 할 수 있는 동작. 버튼은 서버가 준 이 값으로만 보인다. */
export type MatchAction =
  | 'CANCEL_SELECTION'
  | 'ACCEPT'
  | 'REJECT'
  | 'REQUEST_CANCEL'
  | 'ACCEPT_CANCEL'
  | 'REJECT_CANCEL'
  | 'START'
  | 'COMPLETE'

export type MatchSide = 'REQUESTER' | 'COMPANY'
export type MatchCloseReason =
  | 'REJECTED'
  | 'SELECTION_CANCELLED'
  | 'REQUEST_CANCELLED'
  | 'OFFER_WITHDRAWN'
  | 'OFFER_EXPIRED'
  | 'CANCEL_AGREED'

export interface MatchEvent {
  type: 'SELECT' | MatchAction | MatchCloseReason
  state: MatchState
  /** 자동으로 끝난 기록은 null */
  actor: MatchSide | null
  reason: string | null
  createdAt: string
}

export interface MovingMatch {
  id: number
  /** 업체에는 알리지 않으므로 null */
  projectId: number | null
  requestId: number
  offerId: number
  company: { id: number; name: string } & CompanyRating
  /** 선택할 때 고정한 견적. 업체가 원본을 고쳐도 바뀌지 않는다. */
  offer: OfferTermsView & { revision: number }
  move: {
    fromRegion: string
    toRegion: string
    originCondition: QuoteSiteCondition
    destinationCondition: QuoteSiteCondition
    schedule: { moveDate: string; preferredTime: PreferredTime }
    services: { moveType: string; serviceOptions: string[] }
    memo: string | null
    includeInventory: boolean
    attachLayout: boolean
  }
  state: MatchState
  actions: MatchAction[]
  cancelRequest: {
    requestedBy: MatchSide
    status: 'PENDING' | 'ACCEPTED' | 'REJECTED'
    reason: string
    requestedAt: string
  } | null
  selectedAt: string
  confirmedAt: string | null
  startedAt: string | null
  completedAt: string | null
  closedAt: string | null
  closeReason: MatchCloseReason | null
  rejectReason: string | null
  history: MatchEvent[]
}

export interface MatchSummary {
  id: number
  /** projectId·projectName은 요청자 목록에만 있다. */
  projectId?: number
  projectName?: string
  requestId: number
  state: MatchState
  companyName: string
  totalWon: number
  fromRegion: string
  toRegion: string
  /** yyyy-MM-dd(KST) */
  moveDate: string
  preferredTime: PreferredTime
  moveType: string
  offerValidUntil: string
  selectedAt: string
  confirmedAt: string | null
  updatedAt: string
  closeReason: MatchCloseReason | null
}

export interface MatchQuery {
  state?: MatchState[]
  sort?: 'RECENT' | 'MOVE_DATE'
  page?: number
  size?: number
}

/** 업체 선택. 연락처는 매칭이 확정된 업체에게만 공개된다. */
export interface MatchSelectionInput {
  selectKey: string
  offerId: number
  offerRevision: number
  contactName: string
  contactPhone: string
}

/** 프로젝트의 매칭 자리를 차지하는 상태. 하나라도 있으면 다른 업체를 고를 수 없다. */
export const occupyingStates: MatchState[] = ['PENDING', 'CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS', 'COMPLETED']

/** 확정 당사자에게 연락처·상세 주소·현장 배치도가 열리는 상태 */
export const contactOpenStates: MatchState[] = ['CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS', 'COMPLETED']

/** 요청자가 보는 확정 업체의 연락처 */
export interface CompanyContact {
  companyName: string
  representativeName: string | null
  phone: string | null
}

export interface MatchAddress {
  postalCode: string | null
  address: string | null
  addressDetail: string | null
  regionCode: string | null
}

/** 확정된 업체가 보는 고객 연락처와 상세 주소 */
export interface CustomerContact {
  name: string | null
  phone: string | null
  origin: MatchAddress
  destination: MatchAddress
}

/** 상대가 움직여야 바뀔 수 있어 화면이 주기적으로 다시 읽는 상태. 확정 뒤에는 업체가 시작·완료를 처리한다. */
export const waitingStates: MatchState[] = ['PENDING', 'CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS']
