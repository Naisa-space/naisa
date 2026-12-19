import { fetchPartnerMatch, fetchProjectMatch } from '@/entities/moving-match'
import type { NotificationTarget } from '@/entities/notification'
import { fetchPartnerOffer, fetchPartnerRequest, fetchReceivedOffer } from '@/entities/quote-offer'
import { fetchQuoteRequest } from '@/entities/quote-request'

export interface Destination {
  path: string
  /** 이동할 화면이 처음 부르는 조회. 지금도 볼 수 있는지 먼저 확인한다. */
  check: () => Promise<unknown>
}

/** 알림 종류별 이동 화면. 필요한 ID가 빠진 알림이면 null이다. */
export function destinationOf({ screen, projectId, requestId, offerId, matchId }: NotificationTarget): Destination | null {
  const quotes = `/work-spaces/${projectId}/quotes/${requestId}`
  switch (screen) {
    case 'QUOTE_REQUEST':
      return projectId && requestId ? { path: quotes, check: () => fetchQuoteRequest(projectId, requestId) } : null
    case 'OFFER':
      return projectId && requestId && offerId
        ? { path: `${quotes}/offers/${offerId}`, check: () => fetchReceivedOffer(projectId, requestId, offerId) }
        : null
    case 'MATCH':
      return projectId && matchId
        ? { path: `/work-spaces/${projectId}/matches/${matchId}`, check: () => fetchProjectMatch(projectId, matchId) }
        : null
    case 'PARTNER_REQUEST':
      return requestId
        ? { path: `/partner/console/requests/${requestId}`, check: () => fetchPartnerRequest(requestId) }
        : null
    case 'PARTNER_OFFER':
      return offerId ? { path: `/partner/console/offers/${offerId}`, check: () => fetchPartnerOffer(offerId) } : null
    case 'PARTNER_MATCH':
      return matchId ? { path: `/partner/console/matches/${matchId}`, check: () => fetchPartnerMatch(matchId) } : null
    default:
      return null
  }
}
