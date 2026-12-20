/** 계약: docs/07_API_SPEC.md `20단계 이사업체 리뷰·평점 계약`. 시각은 시간대 표시 없는 UTC다. */
export interface CompanyReview {
  id: number
  /** 1~5 정수 */
  rating: number
  /** 서식 없는 글. 글자 그대로 보여 준다. */
  content: string
  /** 업체 답변. 답하지 않았으면 null */
  answer: { content: string; answeredAt: string; updatedAt: string | null } | null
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
  /** 관리자가 숨긴 리뷰. 작성자만 보고 고치거나 지울 수 없다. */
  hidden: boolean
}

export interface ReviewPage {
  content: CompanyReview[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

/** 평균과 리뷰 수는 같은 리뷰에서 구한다. 리뷰가 없으면 rating이 null(평점 없음)이다. */
export interface CompanyRating {
  rating: number | null
  reviewCount: number
}

/** 로그인한 회원에게 공개되는 업체 정보. 연락처·사업자 정보는 없다. */
export interface CompanyProfile extends CompanyRating {
  id: number
  name: string
  introduction: string | null
  /** 이름은 /api/partner-options에서 찾는다 */
  regions: string[]
  moveTypes: string[]
  serviceOptions: string[]
}
