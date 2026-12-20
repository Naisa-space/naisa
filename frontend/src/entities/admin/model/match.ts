/** 계약: docs/07_API_SPEC.md `21단계 관리자 견적·매칭 운영 관리 계약`. 시각은 시간대 표시 없는 UTC다. */
import type { MatchCloseReason, MatchEvent, MatchState, MovingMatch } from '@/entities/moving-match'

/** 기간을 적용할 사건. 그 사건이 일어난 매칭만 찾는다. */
export type MatchBasis = 'SELECTED' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED'

export interface AdminMatch {
  id: number
  requestId: number
  offerId: number
  companyId: number
  companyName: string
  state: MatchState
  /** 선택할 때 고정한 견적 총액 */
  totalWon: number
  fromRegion: string
  toRegion: string
  moveDate: string
  moveType: string
  selectedAt: string
  confirmedAt: string | null
  startedAt: string | null
  completedAt: string | null
  closedAt: string | null
  closeReason: MatchCloseReason | null
  updatedAt: string
}

export interface AdminMatchDetail {
  match: AdminMatch
  cancelRequest: MovingMatch['cancelRequest']
  rejectReason: string | null
  history: MatchEvent[]
}
