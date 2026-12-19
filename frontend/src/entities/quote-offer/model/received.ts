/** 계약: docs/07_API_SPEC.md `17단계 사용자 견적 비교 계약`. 요청자가 받은 견적이다. */
import type { QuoteRequestStatus } from '@/entities/quote-request'

import type { OfferState, OfferTermsView } from './types'

export type ReceivedOfferSort = 'PRICE' | 'SUBMITTED' | 'RATING'

interface ReceivedOfferBase extends Pick<
  OfferTermsView,
  'totalWon' | 'includedServices' | 'transport' | 'validUntilDate' | 'validUntil'
> {
  id: number
  /** 평점을 모으는 기능이 아직 없어 rating은 항상 null(평점 없음)이다. */
  company: { id: number; name: string; rating: number | null }
  state: OfferState
  /** 로그인한 회원 본인의 관심 표시 */
  favorite: boolean
  submittedAt: string
  updatedAt: string
  withdrawnAt: string | null
}

export interface ReceivedOfferSummary extends ReceivedOfferBase {
  conditionalExtraCount: number
}

/** revision은 화면이 본 견적 버전이다. 업체를 선택할 때 그대로 보내 그 사이 바뀌었는지 확인한다. */
export type ReceivedOffer = ReceivedOfferBase & OfferTermsView & { revision: number }

/** 지금 유효한 견적의 확정 총액으로 계산한다. 유효한 견적이 없으면 금액은 null */
export interface OfferPriceStats {
  validCount: number
  minWon: number | null
  maxWon: number | null
  averageWon: number | null
}

export interface ReceivedOfferList {
  requestStatus: QuoteRequestStatus
  closesAt: string | null
  stateCounts: Record<Lowercase<OfferState>, number>
  stats: OfferPriceStats
  offers: ReceivedOfferSummary[]
}
