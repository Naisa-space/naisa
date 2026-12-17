import type { BusinessInfo, PartnerApplication } from '@/entities/partner'

export interface BusinessInfoForm {
  name: string
  businessNumber: string
  representativeName: string
  phone: string
  businessAddress: string
  introduction: string
}

export type BusinessInfoErrors = Partial<Record<keyof BusinessInfoForm, string>>

const WEIGHTS = [1, 3, 7, 1, 3, 7, 1, 3, 5]

/** 서버와 같은 국세청 검증번호 규칙. 화면에서 먼저 알려 주기 위한 것이고 최종 판단은 서버가 한다. */
export function isValidBusinessNumber(input: string): boolean {
  const digits = input.replace(/[\s-]/g, '')
  if (!/^\d{10}$/.test(digits)) return false
  const numbers = [...digits].map(Number)
  let sum = WEIGHTS.reduce((total, weight, index) => total + numbers[index]! * weight, 0)
  sum += Math.floor((numbers[8]! * 5) / 10)
  return (10 - (sum % 10)) % 10 === numbers[9]
}

export const businessInfoFormOf = (application: PartnerApplication): BusinessInfoForm => ({
  name: application.name,
  businessNumber: application.businessNumber ?? '',
  representativeName: application.representativeName ?? '',
  phone: application.phone ?? '',
  businessAddress: application.businessAddress ?? '',
  introduction: application.introduction ?? '',
})

export function toBusinessInfo(
  form: BusinessInfoForm,
): { info: BusinessInfo; errors?: undefined } | { info?: undefined; errors: BusinessInfoErrors } {
  const errors: BusinessInfoErrors = {}
  const required = (value: string, max: number) => value.trim().length > 0 && value.trim().length <= max
  if (!required(form.name, 100)) errors.name = '업체명을 1~100자로 입력해 주세요.'
  if (!isValidBusinessNumber(form.businessNumber)) errors.businessNumber = '사업자등록번호 10자리를 확인해 주세요.'
  if (!required(form.representativeName, 50)) errors.representativeName = '대표자명을 1~50자로 입력해 주세요.'
  if (!/^0\d{8,10}$/.test(form.phone.replace(/[\s-]/g, ''))) {
    errors.phone = '0으로 시작하는 9~11자리 번호를 입력해 주세요.'
  }
  if (!required(form.businessAddress, 255)) errors.businessAddress = '사업장 주소를 입력해 주세요.'
  if (form.introduction.trim().length > 1000) errors.introduction = '소개는 1,000자 이하로 입력해 주세요.'
  if (Object.keys(errors).length > 0) return { errors }
  return {
    info: {
      name: form.name.trim(),
      businessNumber: form.businessNumber.trim(),
      representativeName: form.representativeName.trim(),
      phone: form.phone.trim(),
      businessAddress: form.businessAddress.trim(),
      introduction: form.introduction.trim() || null,
    },
  }
}

export const MAX_DOCUMENT_BYTES = 10 * 1024 * 1024
const ACCEPTED = ['application/pdf', 'image/jpeg', 'image/png']

/** 서버가 파일 내용으로 다시 확인한다. 화면은 명백히 맞지 않는 파일만 먼저 거른다. */
export function documentFileError(file: File): string | null {
  if (file.size === 0) return '빈 파일은 올릴 수 없어요.'
  if (file.size > MAX_DOCUMENT_BYTES) return '증빙 파일은 10MB 이하여야 해요.'
  const extension = file.name.split('.').pop()?.toLowerCase() ?? ''
  if (!ACCEPTED.includes(file.type) && !['pdf', 'jpg', 'jpeg', 'png'].includes(extension)) {
    return 'PDF, JPG, PNG 파일만 올릴 수 있어요.'
  }
  return null
}
