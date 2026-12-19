import { describe, expect, it } from 'vitest'

import { actionTexts } from './actions'

describe('매칭 동작 문구', () => {
  it('취소 요청만 사유가 꼭 필요하다', () => {
    const required = Object.entries(actionTexts).filter(([, text]) => text.reason?.required).map(([action]) => action)
    expect(required).toEqual(['REQUEST_CANCEL'])
  })

  it('되돌릴 수 없는 종료 동작은 위험 동작으로 구분한다', () => {
    const danger = Object.entries(actionTexts).filter(([, text]) => text.variant === 'dangerline').map(([action]) => action)
    expect(danger).toEqual(['CANCEL_SELECTION', 'REJECT', 'REQUEST_CANCEL', 'ACCEPT_CANCEL'])
  })
})
