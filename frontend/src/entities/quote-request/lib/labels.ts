import { ApiClientError } from '@/shared/api'

import type { ParkingCondition, PreferredTime, QuoteMissing, QuoteRequestStatus } from '../model/types'

export const quoteStatusLabels: Record<QuoteRequestStatus, string> = {
  DRAFT: '작성 중',
  OPEN: '견적 모집 중',
  CLOSED: '모집 마감',
  MATCHED: '업체 확정',
  CANCELLED: '취소됨',
}

export const preferredTimeLabels: Record<PreferredTime, string> = {
  MORNING: '오전 (8~12시)',
  AFTERNOON: '오후 (12~18시)',
  FLEXIBLE: '시간 무관',
}

export const parkingLabels: Record<ParkingCondition, string> = {
  AVAILABLE: '주차 가능',
  LIMITED: '제한적(협의 필요)',
  UNAVAILABLE: '주차 불가',
}

export const quoteMissingLabels: Record<QuoteMissing, string> = {
  ORIGIN_ADDRESS: '출발지 주소',
  ORIGIN_REGION: '출발지 지역',
  DESTINATION_ADDRESS: '도착지 주소',
  DESTINATION_REGION: '도착지 지역',
  ORIGIN_CONDITION: '출발지 작업 환경',
  DESTINATION_CONDITION: '도착지 작업 환경',
  MOVE_DATE: '이사 예정일',
  PREFERRED_TIME: '희망 시간',
  MOVE_TYPE: '이사 유형',
}

/** 서버 검증 문구는 그대로, 그 밖에는 안내 문구로 바꾼다. */
export function quoteErrorMessage(error: unknown): string {
  if (!(error instanceof ApiClientError)) return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  if (error.code === 'PROJECT_403') return error.message || '이 작업을 할 권한이 없어요.'
  if (['COMMON_400', 'QUOTE_INCOMPLETE', 'QUOTE_SCHEDULE_400', 'QUOTE_409', 'QUOTE_ACTIVE_409', 'QUOTE_STATE_409',
    'VERSION_409', 'MATCH_ACTIVE_409'].includes(error.code)) {
    return error.message
  }
  if (error.code === 'QUOTE_404') return '견적 요청을 찾을 수 없어요.'
  return '서버와 연결하지 못했어요. 잠시 후 다시 시도해 주세요.'
}
