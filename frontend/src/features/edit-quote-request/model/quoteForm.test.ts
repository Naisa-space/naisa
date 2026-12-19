import { describe, expect, it } from 'vitest'

import type { QuoteRequest } from '@/entities/quote-request'

import { draftInputOf, isQuoteStep, quoteFormOf } from './quoteForm'

const request = {
  origin: { postalCode: '06236', address: '서울', addressDetail: null, regionCode: 'SEOUL' },
  destination: { postalCode: null, address: null, addressDetail: null, regionCode: null },
  originCondition: { floor: -1, elevator: false, parking: 'LIMITED' },
  destinationCondition: { floor: null, elevator: null, parking: null },
  schedule: { moveDate: '2027-03-01', preferredTime: 'MORNING' },
  services: { moveType: 'HOME', serviceOptions: ['CLEANING'] },
  includeInventory: true,
  attachLayout: false,
  memo: null,
} as unknown as QuoteRequest

describe('견적 요청 입력', () => {
  it('서버 값과 화면 값을 서로 바꾼다', () => {
    const form = quoteFormOf(request)
    expect(form.originCondition.floor).toBe('-1')
    expect(form.destinationCondition.floor).toBe('')
    const input = draftInputOf(form)
    expect(input.originCondition).toEqual({ floor: -1, elevator: false, parking: 'LIMITED' })
    expect(input.destinationCondition?.floor).toBeNull()
    expect(input.schedule).toEqual({ moveDate: '2027-03-01', preferredTime: 'MORNING' })
    expect(input.attachments).toEqual({ includeInventory: true, attachLayout: false })
  })

  it('알 수 없는 단계는 받지 않는다', () => {
    expect(isQuoteStep('review')).toBe(true)
    expect(isQuoteStep('payment')).toBe(false)
  })
})
