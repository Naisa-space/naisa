import type { BadgeVariant } from '@naisa/ui'

import { ApiClientError } from '@/shared/api'

import type { MatchState } from '../model/types'

export const matchStateLabels: Record<MatchState, string> = {
  PENDING: '수락 대기',
  CONFIRMED: '매칭 확정',
  CANCEL_PENDING: '취소 협의 중',
  IN_PROGRESS: '이사 진행 중',
  COMPLETED: '이사 완료',
  REJECTED: '업체 거절',
  CANCELLED: '취소됨',
  EXPIRED: '만료됨',
}

export const matchStateBadges: Record<MatchState, BadgeVariant> = {
  PENDING: 'planned',
  CONFIRMED: 'confirmed',
  CANCEL_PENDING: 'danger',
  IN_PROGRESS: 'owned',
  COMPLETED: 'role',
  REJECTED: 'neutral',
  CANCELLED: 'neutral',
  EXPIRED: 'neutral',
}

/** 다른 곳에서 먼저 바뀌어 화면이 최신 상태를 다시 읽어야 하는 오류 */
const staleCodes = ['MATCH_ACTIVE_409', 'MATCH_STATE_409', 'MATCH_OFFER_409', 'MATCH_404', 'OFFER_REVISION_409', 'OFFER_404',
  'QUOTE_STATE_409', 'QUOTE_404']
export const isStaleMatchError = (error: unknown): boolean =>
  error instanceof ApiClientError && staleCodes.includes(error.code)

/** 서버 검증·상태 문구는 그대로, 그 밖에는 안내 문구로 바꾼다. */
export function matchErrorMessage(error: unknown): string {
  if (!(error instanceof ApiClientError)) return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  if (error.code === 'OFFER_REVISION_409') return '그 사이 업체가 견적을 수정했어요. 바뀐 금액과 조건을 확인한 뒤 다시 선택해 주세요.'
  if (error.code === 'PROJECT_403') return '워크스페이스 소유자만 할 수 있어요.'
  if (isStaleMatchError(error) || ['COMMON_400', 'PARTNER_SUSPENDED', 'MATCH_CONTACT_403'].includes(error.code)) {
    return error.message
  }
  return '서버와 연결하지 못했어요. 잠시 후 다시 시도해 주세요.'
}
