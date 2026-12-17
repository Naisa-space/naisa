import type { MovingItem, MovingItemKind, MovingItemRequest } from '@/entities/moving-inventory'

/**
 * 입력 중인 값. 숫자 칸은 비워 둘 수 있어 문자열로 두지만, Vue는 type="number" 입력을 숫자로 바꿔 넣으므로
 * 검증할 때는 문자열·숫자를 모두 받는다. 치수 단위는 mm다.
 */
export interface MovingItemForm {
  kind: MovingItemKind
  name: string
  /** 빈 문자열이면 미분류 */
  roomId: string
  quantity: string | number
  widthMm: string | number
  depthMm: string | number
  heightMm: string | number
}

export type MovingItemFormErrors = Partial<Record<keyof MovingItemForm, string>>

export const MAX_QUANTITY = 9_999
export const MAX_DIMENSION_MM = 1_000_000

export const emptyItemForm = (): MovingItemForm => ({
  kind: 'BOX',
  name: '',
  roomId: '',
  quantity: '1',
  widthMm: '',
  depthMm: '',
  heightMm: '',
})

const text = (value: number | null) => (value === null ? '' : String(value))

export const itemFormOf = (item: MovingItem): MovingItemForm => ({
  kind: item.kind,
  name: item.name,
  roomId: item.roomId ?? '',
  quantity: String(item.quantity),
  widthMm: text(item.widthMm),
  depthMm: text(item.depthMm),
  heightMm: text(item.heightMm),
})

/** 서버와 같은 규칙: 0 초과 1,000,000mm 이하, 소수 셋째 자리까지. 비우면 null(미산정) */
function parseDimension(raw: string | number): { value: number | null; error?: string } {
  const trimmed = String(raw).trim()
  if (!trimmed) return { value: null }
  if (!/^\d+(\.\d{1,3})?$/.test(trimmed)) return { value: null, error: '0보다 큰 숫자를 소수 셋째 자리까지 입력해 주세요.' }
  const value = Number(trimmed)
  if (value <= 0) return { value: null, error: '0보다 커야 해요.' }
  if (value > MAX_DIMENSION_MM) return { value: null, error: '1,000,000mm 이하로 입력해 주세요.' }
  return { value }
}

export function toItemRequest(
  form: MovingItemForm,
): { request: MovingItemRequest; errors?: undefined } | { request?: undefined; errors: MovingItemFormErrors } {
  const errors: MovingItemFormErrors = {}
  const name = form.name.trim()
  if (!name || name.length > 100) errors.name = '이름을 1~100자로 입력해 주세요.'
  const quantityText = String(form.quantity).trim()
  const quantity = Number(quantityText)
  if (!/^\d+$/.test(quantityText) || quantity < 1 || quantity > MAX_QUANTITY) {
    errors.quantity = `수량은 1~${MAX_QUANTITY.toLocaleString('ko-KR')} 사이의 정수예요.`
  }
  const width = parseDimension(form.widthMm)
  const depth = parseDimension(form.depthMm)
  const height = parseDimension(form.heightMm)
  if (width.error) errors.widthMm = width.error
  if (depth.error) errors.depthMm = depth.error
  if (height.error) errors.heightMm = height.error
  if (Object.keys(errors).length > 0) return { errors }
  return {
    request: {
      kind: form.kind,
      name,
      roomId: form.roomId || null,
      quantity,
      widthMm: width.value,
      depthMm: depth.value,
      heightMm: height.value,
    },
  }
}
