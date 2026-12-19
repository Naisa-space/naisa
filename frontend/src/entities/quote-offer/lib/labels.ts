import type { BadgeVariant } from '@naisa/ui'

import { ApiClientError } from '@/shared/api'

import type { OfferState, VehicleSize } from '../model/types'

export const offerStateLabels: Record<OfferState, string> = {
  MATCHED: '매칭됨',
  VALID: '유효',
  EXPIRED: '기간 만료',
  CLOSED: '마감됨',
  WITHDRAWN: '철회됨',
}

export const offerStateBadges: Record<OfferState, BadgeVariant> = {
  MATCHED: 'owned',
  VALID: 'confirmed',
  EXPIRED: 'neutral',
  CLOSED: 'neutral',
  WITHDRAWN: 'danger',
}

export const vehicleSizeLabels: Record<VehicleSize, string> = {
  TON_1: '1톤',
  TON_2_5: '2.5톤',
  TON_3_5: '3.5톤',
  TON_5: '5톤',
  TON_8: '8톤',
  TON_11: '11톤',
}

const wonFormat = new Intl.NumberFormat('ko-KR')
export const formatWon = (won: number): string => `${wonFormat.format(won)}원`

/** 서버의 시간대 없는 UTC 시각까지 남은 시간. 지났으면 빈 문자열 */
export function formatRemaining(utc: string, now = Date.now()): string {
  const ms = new Date(`${utc}Z`).getTime() - now
  if (ms <= 0) return ''
  const hours = Math.floor(ms / 3_600_000)
  if (hours >= 24) return `${Math.floor(hours / 24)}일 ${hours % 24}시간 남음`
  return `${hours}시간 ${Math.floor((ms % 3_600_000) / 60_000)}분 남음`
}

/** 코드를 표시 이름으로. 목록을 아직 못 읽었으면 코드를 그대로 보여 준다. */
export const codeLabel = (options: { code: string; label: string }[] | undefined, code: string): string =>
  options?.find((option) => option.code === code)?.label ?? code

/** 서버 검증·상태 문구는 그대로, 그 밖에는 안내 문구로 바꾼다. */
export function offerErrorMessage(error: unknown): string {
  if (!(error instanceof ApiClientError)) return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  if (error.code === 'QUOTE_404') return '요청을 찾을 수 없어요. 모집이 끝났거나 대상에서 빠졌을 수 있어요.'
  if (error.code === 'COMMON_400' || error.code === 'PARTNER_SUSPENDED' || error.code === 'QUOTE_STATE_409'
    || error.code.startsWith('OFFER_')) {
    return error.message
  }
  return '서버와 연결하지 못했어요. 잠시 후 다시 시도해 주세요.'
}
