import type {
  ParkingCondition,
  PreferredTime,
  QuoteDraftInput,
  QuoteLocation,
  QuoteRequest,
  QuoteSiteCondition,
} from '@/entities/quote-request'

export const QUOTE_STEPS = [
  { key: 'address', label: '주소' },
  { key: 'schedule', label: '일정' },
  { key: 'condition', label: '작업 환경' },
  { key: 'services', label: '이사 유형' },
  { key: 'attachments', label: '이삿짐·배치도' },
  { key: 'review', label: '최종 확인' },
] as const

export type QuoteStep = (typeof QUOTE_STEPS)[number]['key']

/** 화면에서 고치는 값. 숫자 칸은 비워 둘 수 있어 문자열로 둔다. */
export interface QuoteForm {
  origin: QuoteLocation
  destination: QuoteLocation
  originCondition: { floor: string; elevator: boolean | null; parking: ParkingCondition | null }
  destinationCondition: { floor: string; elevator: boolean | null; parking: ParkingCondition | null }
  moveDate: string
  preferredTime: PreferredTime | null
  moveType: string | null
  serviceOptions: string[]
  includeInventory: boolean
  attachLayout: boolean
  memo: string
}

const conditionOf = (condition: QuoteSiteCondition) => ({
  floor: condition.floor === null ? '' : String(condition.floor),
  elevator: condition.elevator,
  parking: condition.parking,
})

export const quoteFormOf = (request: QuoteRequest): QuoteForm => ({
  origin: { ...request.origin },
  destination: { ...request.destination },
  originCondition: conditionOf(request.originCondition),
  destinationCondition: conditionOf(request.destinationCondition),
  moveDate: request.schedule.moveDate ?? '',
  preferredTime: request.schedule.preferredTime,
  moveType: request.services.moveType,
  serviceOptions: [...request.services.serviceOptions],
  includeInventory: request.includeInventory,
  attachLayout: request.attachLayout,
  memo: request.memo ?? '',
})

const floorOf = (value: string) => (value.trim() === '' ? null : Number(value))

/** 임시 저장 입력. 서버는 항목 단위로 덮어쓰므로 지금 화면 값을 모두 보낸다. */
export const draftInputOf = (form: QuoteForm): QuoteDraftInput => ({
  origin: form.origin,
  destination: form.destination,
  originCondition: { ...form.originCondition, floor: floorOf(form.originCondition.floor) },
  destinationCondition: { ...form.destinationCondition, floor: floorOf(form.destinationCondition.floor) },
  schedule: { moveDate: form.moveDate || null, preferredTime: form.preferredTime },
  services: { moveType: form.moveType, serviceOptions: form.serviceOptions },
  attachments: { includeInventory: form.includeInventory, attachLayout: form.attachLayout },
  memo: form.memo,
})

export const isQuoteStep = (value: unknown): value is QuoteStep =>
  QUOTE_STEPS.some((step) => step.key === value)
