/** 계약: docs/07_API_SPEC.md `방문자 통계 (#177)`. 날짜는 한국 날짜다. */
export interface DailyVisitStat {
  statDate: string
  visitorCount: number
  memberVisitorCount: number
  newVisitorCount: number
  cumulativeVisitorCount: number
  signupCount: number
  cumulativeUserCount: number
}

/** 아직 집계 전인 오늘의 지금까지 값 */
export interface TodayVisitStat {
  date: string
  visitorCount: number
  memberVisitorCount: number
  newVisitorCount: number
  cumulativeVisitorCount: number
  signupCount: number
  cumulativeUserCount: number
}

export interface VisitStats {
  days: DailyVisitStat[]
  today: TodayVisitStat
}
