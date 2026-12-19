/** 계약: docs/07_API_SPEC.md `20단계 이사업체 리뷰·평점 계약`. 시각은 시간대 표시 없는 UTC다. */
export interface CompanyReview {
  id: number
  /** 1~5 정수 */
  rating: number
  /** 서식 없는 글. 글자 그대로 보여 준다. */
  content: string
  createdAt: string
  /** 고친 적이 없으면 null */
  updatedAt: string | null
}

export interface ReviewInput {
  rating: number
  content: string
}

/** 매칭의 리뷰와 보는 사람이 할 수 있는 일. 버튼은 서버가 준 이 값으로만 보인다. */
export interface MatchReview {
  review: CompanyReview | null
  canWrite: boolean
  canEdit: boolean
}
