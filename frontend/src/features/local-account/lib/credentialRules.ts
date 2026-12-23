/** 서버 LocalCredentialPolicy와 같은 규칙. 바꿀 때는 두 곳을 같이 바꾼다. */
export const LOGIN_ID_PATTERN = /^[a-z][a-z0-9]{3,19}$/
export const LOGIN_ID_HINT = '영문 소문자로 시작하는 4~20자의 영문 소문자·숫자'

export function isValidLoginId(loginId: string): boolean {
  return LOGIN_ID_PATTERN.test(loginId)
}

export interface PasswordRule {
  id: string
  label: string
  test: (password: string) => boolean
}

export const PASSWORD_RULES: readonly PasswordRule[] = [
  { id: 'length', label: '8~64자', test: (p) => p.length >= 8 && p.length <= 64 },
  { id: 'letters', label: '영문 3자 이상', test: (p) => (p.match(/[A-Za-z]/g)?.length ?? 0) >= 3 },
  { id: 'digit', label: '숫자 포함', test: (p) => /\d/.test(p) },
  { id: 'special', label: '특수문자 포함', test: (p) => /[!-/:-@[-`{-~]/.test(p) },
  { id: 'no-space', label: '공백 없음', test: (p) => p.length > 0 && !/\s/.test(p) },
]

export function passwordRuleResults(password: string): { rule: PasswordRule; met: boolean }[] {
  return PASSWORD_RULES.map((rule) => ({ rule, met: rule.test(password) }))
}

export function isValidPassword(password: string): boolean {
  return PASSWORD_RULES.every((rule) => rule.test(password))
}
