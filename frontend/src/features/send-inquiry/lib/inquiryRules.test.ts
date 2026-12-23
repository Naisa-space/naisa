import { expect, it } from 'vitest'

import { validateInquiry } from './inquiryRules'

const draft = { category: 'BUG' as const, title: '3D가 안 보여요', content: '하얀 화면이에요', email: '' }

it('accepts a draft without email', () => {
  expect(validateInquiry(draft)).toEqual({})
})

it('requires title and content', () => {
  expect(validateInquiry({ ...draft, title: '  ', content: '' })).toEqual({
    title: '제목을 입력해 주세요.',
    content: '내용을 입력해 주세요.',
  })
})

it('checks length and email format', () => {
  const errors = validateInquiry({ ...draft, title: 'a'.repeat(101), content: 'b'.repeat(2001), email: 'nope' })
  expect(errors.title).toContain('100자')
  expect(errors.content).toContain('2000자')
  expect(errors.email).toContain('이메일 형식')
  expect(validateInquiry({ ...draft, email: 'me@example.com' })).toEqual({})
})
