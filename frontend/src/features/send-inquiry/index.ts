export { submitInquiry, trySubmitInquiry } from './api/inquiry'
export { inquiryCategoryLabels, validateInquiry } from './lib/inquiryRules'
export { default as InquiryForm } from './ui/InquiryForm.vue'
export type { InquiryCategory, InquiryDraft, InquiryResult } from './model/types'
