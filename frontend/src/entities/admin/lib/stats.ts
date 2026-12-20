import type { OperationCounts } from '../model/stats'

export type Metric = keyof OperationCounts

/** 지표의 이름과 집계 기준. 서버의 운영 통계 기준 표와 같다. */
export const metrics: Record<Metric, { label: string; basis: string }> = {
  requestsPublished: { label: '견적 요청', basis: '요청을 게시한 날. 마감·취소된 요청도 세요.' },
  offersSubmitted: { label: '견적 제출', basis: '업체가 처음 제출한 날. 만료·철회한 견적도 세고, 수정은 세지 않아요.' },
  matchesConfirmed: { label: '매칭 확정', basis: '업체가 수락한 날. 뒤에 취소·완료된 매칭도 세요.' },
  matchesCompleted: { label: '이사 완료', basis: '이사를 완료한 날.' },
  matchesCancelled: { label: '매칭 취소', basis: '취소된 날. 확정 전 선택 취소도 세고, 업체 거절과 만료는 빼요.' },
  reportsReceived: { label: '신고 접수', basis: '신고를 접수한 날. 모든 대상의 신고를 세요.' },
  reportsHandled: { label: '신고 처리', basis: '조치하거나 기각한 날.' },
}

/** 통계의 수와 같은 목록을 여는 주소. 업체를 주면 그 업체의 수와 같다. */
export function metricLink(metric: Metric, { from, to }: { from: string; to: string }, companyId?: number) {
  const base = { from, to, ...(companyId === undefined ? {} : { companyId: String(companyId) }) }
  switch (metric) {
    case 'requestsPublished':
      return { name: 'admin-quotes', query: base }
    case 'offersSubmitted':
      return { name: 'admin-quotes', query: { ...base, view: 'offers' } }
    case 'matchesConfirmed':
      return { name: 'admin-matches', query: { ...base, basis: 'CONFIRMED' } }
    case 'matchesCompleted':
      return { name: 'admin-matches', query: { ...base, basis: 'COMPLETED' } }
    case 'matchesCancelled':
      return { name: 'admin-matches', query: { ...base, basis: 'CANCELLED' } }
    case 'reportsReceived':
      return { name: 'admin-reports', query: base }
    case 'reportsHandled':
      return { name: 'admin-reports', query: { ...base, basis: 'HANDLED' } }
  }
}
