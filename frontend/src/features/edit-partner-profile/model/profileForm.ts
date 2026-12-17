import type { PartnerProfile, PartnerProfileInput } from '@/entities/partner'

export interface ProfileForm {
  name: string
  representativeName: string
  phone: string
  businessAddress: string
  introduction: string
}

export type ProfileErrors = Partial<Record<keyof ProfileForm, string>>

export const profileFormOf = (profile: PartnerProfile): ProfileForm => ({
  name: profile.name,
  representativeName: profile.representativeName,
  phone: profile.phone,
  businessAddress: profile.businessAddress,
  introduction: profile.introduction ?? '',
})

/** 서버와 같은 길이·연락처 규칙. 사업자등록번호와 상태는 보내지 않는다. */
export function toProfileInput(
  form: ProfileForm,
): { input: PartnerProfileInput; errors?: undefined } | { input?: undefined; errors: ProfileErrors } {
  const errors: ProfileErrors = {}
  const filled = (value: string, max: number) => value.trim().length > 0 && value.trim().length <= max
  if (!filled(form.name, 100)) errors.name = '업체명을 1~100자로 입력해 주세요.'
  if (!filled(form.representativeName, 50)) errors.representativeName = '대표자명을 1~50자로 입력해 주세요.'
  if (!/^0\d{8,10}$/.test(form.phone.replace(/[\s-]/g, ''))) errors.phone = '0으로 시작하는 9~11자리 번호를 입력해 주세요.'
  if (!filled(form.businessAddress, 255)) errors.businessAddress = '사업장 주소를 입력해 주세요.'
  if (form.introduction.trim().length > 1000) errors.introduction = '소개는 1,000자 이하로 입력해 주세요.'
  if (Object.keys(errors).length > 0) return { errors }
  return {
    input: {
      name: form.name.trim(),
      representativeName: form.representativeName.trim(),
      phone: form.phone.trim(),
      businessAddress: form.businessAddress.trim(),
      introduction: form.introduction.trim() || null,
    },
  }
}
