import type { MatchFilter } from './types'

/** 이력의 상태 묶음. 사용자와 업체 화면이 함께 쓴다. states가 비면 전체다. */
export const historyFilters: [MatchFilter, ...MatchFilter[]] = [
  { value: 'ALL', label: '전체', states: [] },
  { value: 'ACTIVE', label: '진행 중', states: ['PENDING', 'CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS'] },
  { value: 'COMPLETED', label: '이사 완료', states: ['COMPLETED'] },
  { value: 'ENDED', label: '거절·취소·만료', states: ['REJECTED', 'CANCELLED', 'EXPIRED'] },
]
