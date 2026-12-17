import type { MovingItem, MovingItemKind, MovingItemSource } from '../model/types'

export const movingKindLabels: Record<MovingItemKind, string> = {
  FURNITURE: '가구',
  BOX: '박스',
  OTHER: '기타',
}

export const movingSourceLabels: Record<MovingItemSource, string> = {
  OWNED_FURNITURE: '보유 가구',
  MANUAL: '직접 추가',
}

const volumeFormat = new Intl.NumberFormat('ko-KR', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
})
const lengthFormat = new Intl.NumberFormat('ko-KR', { maximumFractionDigits: 3 })

/** 서버의 m³ 값을 소수 둘째 자리로 반올림해 표시한다. 0보다 크지만 0.005 미만이면 0으로 보이지 않게 한다. */
export function formatVolume(cubicMeters: number): string {
  if (cubicMeters > 0 && cubicMeters < 0.005) return '0.01 m³ 미만'
  return `${volumeFormat.format(cubicMeters)} m³`
}

/** 가로 × 깊이 × 높이(mm). 없는 치수는 `?`로 둔다. */
export function formatDimensions(item: Pick<MovingItem, 'widthMm' | 'depthMm' | 'heightMm'>): string {
  const values = [item.widthMm, item.depthMm, item.heightMm]
  if (values.every((value) => value === null)) return '치수 없음'
  return `${values.map((value) => (value === null ? '?' : lengthFormat.format(value))).join(' × ')} mm`
}
