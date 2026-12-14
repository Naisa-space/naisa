export type LayoutShareState = 'ACTIVE' | 'EXPIRED' | 'REVOKED'

export interface LayoutShareStatus {
  id: number
  projectId: number
  versionId: number
  state: LayoutShareState
  /** 시간대 표시 없는 UTC */
  expiresAt: string
  /** 시간대 표시 없는 UTC */
  createdAt: string
}

export interface IssuedLayoutShare extends LayoutShareStatus {
  /** 발급·재발급 응답에서만 한 번 제공된다. */
  token: string
  url: string
}
