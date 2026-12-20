/** 계약: docs/07_API_SPEC.md `14단계 관리자 페이지·업체 승인 계약` */
import type {
  PartnerApplication,
  PartnerApprovalStatus,
  PartnerBusinessStatus,
  PartnerServiceStatus,
  PartnerProfile,
} from '@/entities/partner'
import type { UserRole } from '@/entities/user'

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface AdminDashboard {
  pendingApplications: number
  rejectedApplications: number
  activePartners: number
  suspendedPartners: number
}

export interface ReviewSummary {
  id: number
  managerId: number
  name: string
  businessNumber: string | null
  representativeName: string | null
  approvalStatus: PartnerApprovalStatus
  /** 시간대 표시 없는 UTC */
  submittedAt: string | null
  reviewedAt: string | null
}

export type ReviewEventType = 'SUBMITTED' | 'APPROVED' | 'REJECTED'

export interface ReviewEvent {
  id: number
  companyId: number
  eventType: ReviewEventType
  /** 제출은 신청자, 승인·반려는 관리자 */
  actorId: number
  reason: string | null
  createdAt: string
}

export interface ReviewDetail {
  application: PartnerApplication
  applicant: { id: number; displayName: string; email: string | null; role: UserRole }
  history: ReviewEvent[]
}

export interface PartnerSummary {
  id: number
  managerId: number
  name: string
  businessNumber: string
  businessStatus: PartnerBusinessStatus
  serviceStatus: PartnerServiceStatus
  serviceStatusReason: string | null
  approvedAt: string | null
  updatedAt: string
}

export type AuditAction =
  | 'PARTNER_APPROVE'
  | 'PARTNER_REJECT'
  | 'PARTNER_SUSPEND'
  | 'PARTNER_RESUME'
  | 'REPORT_RESOLVE'
  | 'REPORT_DISMISS'
  | 'REVIEW_HIDE'
export type AuditTarget = 'PARTNER_COMPANY' | 'REPORT' | 'REVIEW'

export interface AuditLog {
  id: number
  adminId: number
  action: AuditAction
  targetType: AuditTarget
  targetId: number
  targetUserId: number | null
  beforeState: string | null
  afterState: string | null
  beforeRole: UserRole | null
  afterRole: UserRole | null
  reason: string | null
  createdAt: string
}

export type { PartnerProfile }
