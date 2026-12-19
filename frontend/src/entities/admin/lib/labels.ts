import type { AuditAction, ReviewEventType } from '../model/types'

export const auditActionLabels: Record<AuditAction, string> = {
  PARTNER_APPROVE: '가입 승인',
  PARTNER_REJECT: '가입 반려',
  PARTNER_SUSPEND: '이용 정지',
  PARTNER_RESUME: '이용 정지 해제',
}

export const reviewEventLabels: Record<ReviewEventType, string> = {
  SUBMITTED: '제출',
  APPROVED: '승인',
  REJECTED: '반려',
}
