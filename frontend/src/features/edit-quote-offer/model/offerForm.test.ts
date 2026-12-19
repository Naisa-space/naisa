import { describe, expect, it } from 'vitest'

import { emptyLine, emptyOfferForm, kstToday, offerFormOf, offerInputOf, offerTotal, validateOffer } from './offerForm'

const line = (name: string, amount: string, condition = '') => ({ ...emptyLine(), name, amount, condition })
const filled = () => ({
  ...emptyOfferForm(),
  base: '1,000,000',
  details: [line('포장 자재', '50,000'), emptyLine()],
  fixedExtras: [line('사다리차', '120000')],
  conditionalExtras: [line('대기료', '30000', '1시간 이상 대기할 때')],
  includedServices: ['PACKING'],
  vehicleSize: 'TON_5' as const,
  validUntilDate: '2026-12-25',
})
const validate = (form: ReturnType<typeof emptyOfferForm>) => validateOffer(form, '2026-12-20', '2026-12-31')

describe('offerForm', () => {
  it('조건부 추가 비용은 총액에서 빠진다', () => {
    expect(offerTotal(filled())).toBe(1_170_000)
  })

  it('빈 줄을 빼고 요청 본문으로 바꾼다', () => {
    const form = filled()
    expect(validate(form)).toEqual({})
    expect(offerInputOf(form)).toMatchObject({
      baseWon: 1_000_000,
      details: [{ name: '포장 자재', amountWon: 50_000 }],
      totalWon: 1_170_000,
      conditionalExtras: [{ name: '대기료', amountWon: 30_000, condition: '1시간 이상 대기할 때' }],
      vehicleCount: 1,
      crewCount: 2,
    })
  })

  it('입력 위치별로 잘못된 값을 알려 준다', () => {
    const form = {
      ...filled(), base: '0', details: [line('', '십만')], conditionalExtras: [line('대기료', '1')],
      vehicleSize: '' as const, vehicleCount: '11', crewCount: '', validUntilDate: '2027-01-01',
    }
    expect(Object.keys(validate(form))).toEqual([
      'base', 'details.0.name', 'details.0.amount', 'conditionalExtras.0.condition',
      'vehicleSize', 'vehicleCount', 'crewCount', 'validUntilDate',
    ])
    expect(validate({ ...filled(), validUntilDate: '2026-12-19' })).toHaveProperty('validUntilDate')
  })

  it('제출한 견적을 다시 채우면 같은 본문이 된다', () => {
    const input = offerInputOf(filled())
    const { vehicleSize, vehicleCount, crewCount, ...rest } = input
    const form = offerFormOf({ ...rest, transport: { vehicleSize, vehicleCount, crewCount }, validUntil: '' })
    expect(offerInputOf(form)).toEqual(input)
  })

  it('오늘은 한국 날짜다', () => {
    expect(kstToday(Date.UTC(2026, 11, 19, 15))).toBe('2026-12-20')
  })
})
