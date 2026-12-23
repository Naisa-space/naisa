import type { BadgeVariant } from '@naisa/ui'

import type { InquiryCategory, InquiryStatus } from '../model/inquiry'

export const INQUIRY_MEMO_MAX = 500

export const inquiryStatusLabels: Record<InquiryStatus, string> = { RECEIVED: '확인 전', RESOLVED: '처리 완료' }

export const inquiryStatusBadges: Record<InquiryStatus, BadgeVariant> = { RECEIVED: 'planned', RESOLVED: 'confirmed' }

export const inquiryCategoryLabels: Record<InquiryCategory, string> = {
  QUESTION: '이용 문의',
  BUG: '오류 제보',
  SUGGESTION: '기능 제안',
  OTHER: '기타',
}
