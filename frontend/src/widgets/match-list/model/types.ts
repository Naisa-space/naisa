import type { MatchState } from '@/entities/moving-match'

/** 주소의 state 값과 서버에 보낼 상태 묶음 */
export interface MatchFilter {
  value: string
  label: string
  states: MatchState[]
}
