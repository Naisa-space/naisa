export type NotificationType =
  | 'QUOTE_REQUEST_RECEIVED'
  | 'QUOTE_REQUEST_CLOSED'
  | 'OFFER_RECEIVED'
  | 'OFFER_EXPIRED'
  | 'MATCH_REQUESTED'
  | 'MATCH_ACCEPTED'
  | 'MATCH_REJECTED'
  | 'MATCH_CANCEL_REQUESTED'
  | 'MATCH_CANCEL_REJECTED'
  | 'MATCH_CANCELLED'
  | 'MATCH_EXPIRED'
  | 'MATCH_STARTED'
  | 'MATCH_COMPLETED'
  | 'MOVE_REMINDER'

/** 이동할 화면. PARTNER_는 업체 콘솔이다. */
export type NotificationScreen =
  | 'QUOTE_REQUEST'
  | 'OFFER'
  | 'MATCH'
  | 'PARTNER_REQUEST'
  | 'PARTNER_OFFER'
  | 'PARTNER_MATCH'

/** 화면마다 필요한 ID만 채워지고 나머지는 null이다. */
export interface NotificationTarget {
  screen: NotificationScreen
  projectId: number | null
  requestId: number | null
  offerId: number | null
  matchId: number | null
}

/** 견적·매칭 알림. createdAt은 UTC */
export interface ServiceNotification {
  id: number
  type: NotificationType
  title: string
  body: string
  target: NotificationTarget
  read: boolean
  createdAt: string
}

export interface NotificationSlice {
  content: ServiceNotification[]
  /** 이어서 볼 위치. null이면 마지막 */
  nextBefore: number | null
}
