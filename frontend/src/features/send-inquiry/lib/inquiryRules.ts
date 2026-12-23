import type { InquiryCategory, InquiryDraft } from '../model/types'

export const INQUIRY_TITLE_MAX = 100
export const INQUIRY_CONTENT_MAX = 2000
export const INQUIRY_EMAIL_MAX = 254

export const inquiryCategoryLabels: Record<InquiryCategory, string> = {
  QUESTION: '이용 문의',
  BUG: '오류 제보',
  SUGGESTION: '기능 제안',
  OTHER: '기타',
}

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export interface InquiryErrors {
  title?: string
  content?: string
  email?: string
}

/** 서버 규칙과 같은 입력 검사. 이메일은 비워도 된다. */
export function validateInquiry(draft: InquiryDraft): InquiryErrors {
  const errors: InquiryErrors = {}
  const title = draft.title.trim()
  const content = draft.content.trim()
  const email = draft.email.trim()
  if (!title) errors.title = '제목을 입력해 주세요.'
  else if (title.length > INQUIRY_TITLE_MAX) errors.title = `제목은 ${INQUIRY_TITLE_MAX}자까지 쓸 수 있어요.`
  if (!content) errors.content = '내용을 입력해 주세요.'
  else if (content.length > INQUIRY_CONTENT_MAX) errors.content = `내용은 ${INQUIRY_CONTENT_MAX}자까지 쓸 수 있어요.`
  if (email && (email.length > INQUIRY_EMAIL_MAX || !EMAIL_PATTERN.test(email))) {
    errors.email = '이메일 형식이 맞지 않아요. 예) name@example.com'
  }
  return errors
}
