/** 계약: docs/07_API_SPEC.md `문의·피드백 계약 (#181)` */
export type InquiryCategory = 'QUESTION' | 'BUG' | 'SUGGESTION' | 'OTHER'
export type InquiryStatus = 'RECEIVED' | 'RESOLVED'

export interface AdminInquiry {
  id: number
  /** 비회원이 보냈으면 null */
  userId: number | null
  userName: string | null
  category: InquiryCategory
  title: string
  content: string
  email: string | null
  status: InquiryStatus
  adminMemo: string | null
  handledAt: string | null
  createdAt: string
  workspaceId: number | null
  workspaceAvailable: boolean
  photoCount: number
}
