/** 계약: docs/07_API_SPEC.md `21단계 관리자 견적·매칭 운영 관리 계약`의 운영 통계 기준 */
export interface OperationCounts {
  requestsPublished: number
  offersSubmitted: number
  matchesConfirmed: number
  matchesCompleted: number
  matchesCancelled: number
  reportsReceived: number
  reportsHandled: number
}

export interface OperationStats {
  /** 실제로 센 기간(한국 날짜, 양 끝 포함) */
  from: string
  to: string
  counts: OperationCounts
  /** 기간과 관계없이 지금 처리를 기다리는 신고 */
  openReports: number
}

export interface CompanyOperationStats extends Omit<OperationCounts, 'requestsPublished'> {
  companyId: number
  companyName: string
}
