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

export interface PublicLayoutShare {
  version: { id: number; versionNo: number; createdAt: string }
  expiresAt: string
  coordinateSystem: {
    origin: 'TOP_LEFT'
    positiveX: 'RIGHT'
    positiveZ: 'DOWN'
    unit: 'MM'
    rotation: 'CLOCKWISE'
  }
  pages: PublicLayoutPage[]
  guides: PublicPageGuide[]
}

export interface PublicLayoutPage {
  id: string
  name: string
  wallpaper: string
  floorPlan: { width: number; depth: number } | null
  rooms: Array<{
    id: string
    name: string
    width: number
    depth: number
    height: number
    x: number
    z: number
    openings: Array<{ type: string; wall: string; offset: number; width: number }>
  }>
  furniture: Array<{
    id: string
    number: number
    kind: string
    name: string
    status: string
    width: number
    depth: number
    height: number
    x: number
    z: number
    rotation: number
  }>
}

export interface PublicPageGuide {
  pageId: string
  pageName: string
  rooms: Array<{
    roomId: string | null
    roomName: string
    furniture: Array<{
      id: string
      number: number
      name: string
      x: number
      z: number
      offsetFromLeft: number | null
      offsetFromTop: number | null
      rotationDegrees: number
      facing: string
    }>
  }>
}
