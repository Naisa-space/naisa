import { apiClient, ApiClientError, getCsrfToken } from '@/shared/api'

import type { InquiryDraft, InquiryResult } from '../model/types'

/** 문의를 보낸다. 로그인하지 않아도 보낼 수 있고, 로그인했으면 서버가 회원 번호를 함께 남긴다. */
export async function submitInquiry(draft: InquiryDraft): Promise<void> {
  const email = draft.email.trim()
  await apiClient.post('/inquiries', {
    category: draft.category,
    title: draft.title.trim(),
    content: draft.content.trim(),
    ...(email ? { email } : {}),
  }, { headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })
}

/** 보내고 폼이 보여 줄 결과로 바꾼다. 429는 1시간 안에 너무 많이 보낸 경우다. */
export async function trySubmitInquiry(draft: InquiryDraft): Promise<InquiryResult> {
  try {
    await submitInquiry(draft)
    return 'ok'
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 429) return 'limited'
    return 'failed'
  }
}
