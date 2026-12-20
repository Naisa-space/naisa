import { ApiClientError } from '@/shared/api'

import type { CompanyRating } from '../model/types'

/** 리뷰와 답변의 최대 길이. 서버와 같다. */
export const REVIEW_MAX_LENGTH = 1000

export const ratingLabels: Record<number, string> = { 1: '별로예요', 2: '아쉬워요', 3: '보통이에요', 4: '좋아요', 5: '아주 좋아요' }

/** 견적 카드·비교표·프로필이 함께 쓰는 평균 평점과 리뷰 수 */
export const ratingText = ({ rating, reviewCount }: CompanyRating): string =>
  rating === null ? '평점 없음' : `평점 ${rating.toFixed(1)} · 리뷰 ${reviewCount.toLocaleString('ko-KR')}개`

/** 다른 탭에서 먼저 쓰거나 지웠거나 관리자가 숨겨 화면이 최신 상태를 다시 읽어야 하는 오류 */
export const isStaleReviewError = (error: unknown): boolean =>
  error instanceof ApiClientError && ['REVIEW_409', 'REVIEW_404', 'REVIEW_STATE_409', 'REVIEW_HIDDEN_409'].includes(error.code)

/** 서버의 검증·상태 문구는 그대로, 그 밖에는 안내 문구로 바꾼다. */
export function reviewErrorMessage(error: unknown): string {
  if (!(error instanceof ApiClientError)) return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  if (error.code === 'PROJECT_403') return '워크스페이스 소유자만 할 수 있어요.'
  if (error.code.startsWith('REVIEW_') || ['COMMON_400', 'MATCH_404', 'PARTNER_COMPANY_404', 'PARTNER_SUSPENDED'].includes(error.code)) {
    return error.message
  }
  return '서버와 연결하지 못했어요. 잠시 후 다시 시도해 주세요.'
}
