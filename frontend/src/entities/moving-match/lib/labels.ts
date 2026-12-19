import type { BadgeVariant } from '@naisa/ui'

import { ApiClientError } from '@/shared/api'

import type { MatchCloseReason, MatchEvent, MatchSide, MatchState } from '../model/types'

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

export const matchSideLabels: Record<MatchSide, string> = { REQUESTER: '고객', COMPANY: '업체' }

export const matchEventLabels: Record<MatchEvent['type'], string> = {
  SELECT: '업체 선택',
  CANCEL_SELECTION: '선택 취소',
  ACCEPT: '매칭 수락',
  REJECT: '매칭 거절',
  REQUEST_CANCEL: '취소 요청',
  ACCEPT_CANCEL: '취소 동의',
  REJECT_CANCEL: '취소 거절',
  START: '이사 시작',
  COMPLETE: '이사 완료',
  REJECTED: '매칭 거절',
  SELECTION_CANCELLED: '선택 취소',
  REQUEST_CANCELLED: '견적 요청 취소',
  OFFER_WITHDRAWN: '견적 철회로 만료',
  OFFER_EXPIRED: '견적 유효기간 만료',
  CANCEL_AGREED: '취소 확정',
}

/** 완료 없이 끝난 이유. 고객과 업체 화면이 함께 쓴다. */
export const matchEndTexts: Record<MatchCloseReason, string> = {
  REJECTED: '업체가 매칭을 거절했어요.',
  SELECTION_CANCELLED: '고객이 업체 선택을 취소했어요.',
  REQUEST_CANCELLED: '견적 요청이 취소되어 매칭도 끝났어요.',
  OFFER_WITHDRAWN: '업체가 견적을 철회해 매칭이 끝났어요.',
  OFFER_EXPIRED: '견적 유효기간 안에 수락되지 않아 매칭이 끝났어요.',
  CANCEL_AGREED: '양쪽이 동의해 확정된 매칭을 취소했어요.',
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
