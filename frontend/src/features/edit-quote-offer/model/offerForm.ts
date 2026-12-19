import type { OfferInput, OfferTermsView, VehicleSize } from '@/entities/quote-offer'

/** 입력 중인 비용 한 줄. 금액은 쉼표를 허용하는 문자열이다. condition은 조건부 추가 비용에서만 쓴다. */
export interface CostLineForm {
  id: number
  name: string
  amount: string
  condition: string
}

export interface OfferForm {
  base: string
  details: CostLineForm[]
  fixedExtras: CostLineForm[]
  conditionalExtras: CostLineForm[]
  includedServices: string[]
  vehicleSize: VehicleSize | ''
  vehicleCount: string
  crewCount: string
  validUntilDate: string
}

export type OfferErrors = Record<string, string>
type CostGroup = 'details' | 'fixedExtras' | 'conditionalExtras'

/** 서버(OfferPrice·OfferTransport·OfferTerms)와 같은 상한 */
export const offerLimits = { won: 1_000_000_000, lines: 20, name: 50, condition: 200, vehicles: 10, crew: 30 }

let nextLineId = 0
export const emptyLine = (): CostLineForm => ({ id: ++nextLineId, name: '', amount: '', condition: '' })

export const emptyOfferForm = (): OfferForm => ({
  base: '',
  details: [],
  fixedExtras: [],
  conditionalExtras: [],
  includedServices: [],
  vehicleSize: '',
  vehicleCount: '1',
  crewCount: '2',
  validUntilDate: '',
})

/** 제출한 견적을 수정 화면에 채운다. */
export const offerFormOf = (offer: OfferTermsView): OfferForm => {
  const lines = (costs: { name: string; amountWon: number; condition?: string }[]) =>
    costs.map((cost) => ({
      ...emptyLine(), name: cost.name, amount: String(cost.amountWon), condition: cost.condition ?? '',
    }))
  return {
    base: String(offer.baseWon),
    details: lines(offer.details),
    fixedExtras: lines(offer.fixedExtras),
    conditionalExtras: lines(offer.conditionalExtras),
    includedServices: [...offer.includedServices],
    vehicleSize: offer.transport.vehicleSize,
    vehicleCount: String(offer.transport.vehicleCount),
    crewCount: String(offer.transport.crewCount),
    validUntilDate: offer.validUntilDate,
  }
}

/** 숫자와 쉼표만 받는다. 읽을 수 없으면 NaN */
export function parseNumber(text: string): number {
  const digits = text.replace(/[,\s]/g, '')
  return /^\d+$/.test(digits) ? Number(digits) : Number.NaN
}

/** 아무것도 적지 않은 줄은 없는 것으로 본다. */
const isBlank = (line: CostLineForm) => !line.name.trim() && !line.amount.trim() && !line.condition.trim()
const amountOrZero = (text: string) => parseNumber(text) || 0

/** 확정 총액 = 기본 비용 + 상세 항목 + 확정 추가 비용. 조건부 추가 비용은 넣지 않는다. */
export const offerTotal = (form: OfferForm): number =>
  [form.base, ...form.details.map((line) => line.amount), ...form.fixedExtras.map((line) => line.amount)]
    .reduce((sum, amount) => sum + amountOrZero(amount), 0)

function amountError(text: string): string {
  const won = parseNumber(text)
  if (Number.isNaN(won)) return '금액을 숫자로 입력해 주세요.'
  return won < 1 || won > offerLimits.won ? '1원 이상 10억 원 이하로 입력해 주세요.' : ''
}

function countError(text: string, max: number, unit: string): string {
  const count = parseNumber(text)
  return count >= 1 && count <= max ? '' : `1${unit} 이상 ${max}${unit} 이하로 입력해 주세요.`
}

/** 화면 검증. 서버가 같은 규칙을 다시 확인한다. 키는 `details.0.amount`처럼 입력 위치다. */
export function validateOffer(form: OfferForm, today: string, moveDate: string): OfferErrors {
  const errors: OfferErrors = {}
  const set = (key: string, message: string) => {
    if (message) errors[key] = message
  }
  set('base', amountError(form.base))
  const groups: CostGroup[] = ['details', 'fixedExtras', 'conditionalExtras']
  for (const group of groups) {
    form[group].forEach((line, index) => {
      if (isBlank(line)) return
      if (!line.name.trim()) set(`${group}.${index}.name`, '항목 이름을 입력해 주세요.')
      set(`${group}.${index}.amount`, amountError(line.amount))
      if (group === 'conditionalExtras' && !line.condition.trim()) {
        set(`${group}.${index}.condition`, '비용이 생기는 조건을 입력해 주세요.')
      }
    })
  }
  if (!form.vehicleSize) set('vehicleSize', '차량 규모를 골라 주세요.')
  set('vehicleCount', countError(form.vehicleCount, offerLimits.vehicles, '대'))
  set('crewCount', countError(form.crewCount, offerLimits.crew, '명'))
  if (!form.validUntilDate) set('validUntilDate', '견적 유효기간을 골라 주세요.')
  else if (form.validUntilDate < today || form.validUntilDate > moveDate) {
    set('validUntilDate', '오늘부터 이사일까지 고를 수 있어요.')
  }
  return errors
}

/** 검증을 통과한 입력을 요청 본문으로 바꾼다. */
export function offerInputOf(form: OfferForm): OfferInput {
  const lines = (group: CostLineForm[]) =>
    group.filter((line) => !isBlank(line)).map((line) => ({ name: line.name.trim(), amountWon: parseNumber(line.amount) }))
  return {
    baseWon: parseNumber(form.base),
    details: lines(form.details),
    fixedExtras: lines(form.fixedExtras),
    totalWon: offerTotal(form),
    conditionalExtras: form.conditionalExtras.filter((line) => !isBlank(line)).map((line) => ({
      name: line.name.trim(), amountWon: parseNumber(line.amount), condition: line.condition.trim(),
    })),
    includedServices: [...form.includedServices],
    vehicleSize: form.vehicleSize as VehicleSize,
    vehicleCount: parseNumber(form.vehicleCount),
    crewCount: parseNumber(form.crewCount),
    validUntilDate: form.validUntilDate,
  }
}

/** 오늘(KST) yyyy-MM-dd */
export const kstToday = (now = Date.now()): string => new Date(now + 9 * 3_600_000).toISOString().slice(0, 10)
