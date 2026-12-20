import type { BadgeVariant } from '@naisa/ui'

import { ApiClientError } from '@/shared/api'

import type { ReportReason, ReportStatus, ReportTargetType } from '../model/report'

export const reportStatusLabels: Record<ReportStatus, string> = {
  RECEIVED: '처리 대기',
  RESOLVED: '조치함',
  DISMISSED: '기각',
}

export const reportStatusBadges: Record<ReportStatus, BadgeVariant> = {
  RECEIVED: 'planned',
  RESOLVED: 'confirmed',
  DISMISSED: 'neutral',
}

export const reportTargetLabels: Record<ReportTargetType, string> = { MEMBER: '회원', COMPANY: '업체', REVIEW: '리뷰' }

export const reportReasonLabels: Record<ReportReason, string> = {
  FRAUD: '사기·금전 요구',
  FALSE_INFORMATION: '사실과 다른 정보',
  NO_SHOW: '약속 불이행·연락 두절',
  ABUSE: '욕설·괴롭힘',
  PRIVACY: '개인정보 노출',
  SPAM: '광고·도배',
  OTHER: '기타',
}

/** 처리·숨김 사유의 최대 길이. 서버와 같다. */
export const ADMIN_REASON_MAX = 500

/** 문제가 없으면 빈 문자열 */
export function adminReasonError(reason: string): string {
  const { length } = reason.trim()
  return length > 0 && length <= ADMIN_REASON_MAX ? '' : `사유를 1~${ADMIN_REASON_MAX}자로 입력해 주세요.`
}

/** 다른 관리자나 작성자가 먼저 바꿔 최신 상태를 다시 읽어야 하는 오류 */
export const isStaleReportError = (error: unknown): boolean =>
  error instanceof ApiClientError && ['REPORT_STATE_409', 'REPORT_404', 'REVIEW_404'].includes(error.code)

export function reportErrorMessage(error: unknown): string {
  if (!(error instanceof ApiClientError)) return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  switch (error.code) {
    case 'REPORT_STATE_409':
      return '다른 관리자가 먼저 다른 결과로 처리했어요. 최신 처리 결과를 확인해 주세요.'
    case 'REPORT_404':
      return '신고를 찾을 수 없어요.'
    case 'REVIEW_404':
      return '작성자가 이미 지운 리뷰예요.'
    case 'AUTH_ADMIN_403':
      return '관리자만 할 수 있어요. 권한이 바뀌었다면 다시 로그인해 주세요.'
    case 'COMMON_400':
      return error.message
    default:
      return '서버와 연결하지 못했어요. 잠시 후 다시 시도해 주세요.'
  }
}
