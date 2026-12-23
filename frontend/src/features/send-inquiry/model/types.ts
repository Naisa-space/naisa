export type InquiryCategory = 'QUESTION' | 'BUG' | 'SUGGESTION' | 'OTHER'

export interface InquiryDraft {
  category: InquiryCategory
  title: string
  content: string
  /** 답변을 받고 싶을 때만 적는다. 빈 문자열이면 보내지 않는다. */
  email: string
  workspaceId?: number
  photos?: File[]
}

/** 폼이 보여 줄 결과. limited는 1시간 안에 너무 많이 보낸 경우다. */
export type InquiryResult = 'ok' | 'limited' | 'failed' | 'invalid-attachment'
