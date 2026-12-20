/** 계약: docs/07_API_SPEC.md `21단계 관리자 견적·매칭 운영 관리 계약`. 시각은 시간대 표시 없는 UTC다. */
import type { AuditLog } from './types'

export type ReportTargetType = 'MEMBER' | 'COMPANY' | 'REVIEW'
export type ReportStatus = 'RECEIVED' | 'RESOLVED' | 'DISMISSED'
export type ReportResult = Exclude<ReportStatus, 'RECEIVED'>
export type ReportReason = 'FRAUD' | 'FALSE_INFORMATION' | 'NO_SHOW' | 'ABUSE' | 'PRIVACY' | 'SPAM' | 'OTHER'
/** 기간을 적용할 사건. HANDLED는 처리한 신고만 찾는다. */
export type ReportBasis = 'RECEIVED' | 'HANDLED'

export interface AdminReport {
  id: number
  targetType: ReportTargetType
  targetId: number
  /** 신고된 업체나 리뷰를 받은 업체 */
  companyName: string | null
  reason: ReportReason
  status: ReportStatus
  createdAt: string
  handledAt: string | null
}

interface ReportParty {
  id: number
  displayName: string
}

/** 관리자가 보는 리뷰. hiddenAt이 있으면 공개 화면과 평점에서 빠져 있다. */
export interface ModeratedReview {
  id: number
  companyId: number
  authorId: number
  rating: number
  content: string
  createdAt: string
  hiddenAt: string | null
  hiddenReason: string | null
}

export interface AdminReportDetail {
  id: number
  targetType: ReportTargetType
  targetId: number
  reporter: ReportParty
  targetUser: ReportParty | null
  company: { id: number; name: string } | null
  /** 지금 리뷰. 작성자가 지웠으면 null */
  review: ModeratedReview | null
  /** 신고한 순간의 리뷰 본문 */
  reportedContent: string | null
  matchId: number | null
  reason: ReportReason
  detail: string | null
  status: ReportStatus
  handledBy: ReportParty | null
  handleReason: string | null
  handledAt: string | null
  createdAt: string
  history: AuditLog[]
}
