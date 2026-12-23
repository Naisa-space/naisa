import { describe, expect, it } from 'vitest'
import { isValidLoginId, isValidPassword, passwordRuleResults } from './credentialRules'

const unmet = (password: string) => passwordRuleResults(password).filter((r) => !r.met).map((r) => r.rule.label)

describe('login id', () => {
  it.each(['abcd', 'naisa2026', 'a1b2c3d4e5f6g7h8i9j0'])('accepts %s', (id) => {
    expect(isValidLoginId(id)).toBe(true)
  })
  it.each(['abc', '1abcd', 'Abcd', 'ab_cd', 'a1b2c3d4e5f6g7h8i9j0k', ''])('rejects %s', (id) => {
    expect(isValidLoginId(id)).toBe(false)
  })
})

describe('password rules', () => {
  it('meets the letters rule as soon as three letters are typed', () => {
    expect(unmet('ab')).toContain('영문 3자 이상')
    expect(unmet('abc')).not.toContain('영문 3자 이상')
  })
  it('does not require an uppercase first letter', () => {
    expect(isValidPassword('abc12345!')).toBe(true)
  })
  it('matches the server rules', () => {
    expect(unmet('')).toEqual(['8~64자', '영문 3자 이상', '숫자 포함', '특수문자 포함', '공백 없음'])
    expect(unmet('ab1!')).toEqual(['8~64자', '영문 3자 이상'])
    expect(unmet('abcdefgh')).toEqual(['숫자 포함', '특수문자 포함'])
    expect(unmet('abc 1234!')).toEqual(['공백 없음'])
    expect(unmet(`${'a'.repeat(63)}1!`)).toEqual(['8~64자'])
  })
})
