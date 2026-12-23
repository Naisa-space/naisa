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
  wallpaper: 'ivory' | 'white' | 'gray' | 'sand' | 'blush' | 'sky' | 'lily' | 'aloe'
  floorPlan: { width: number; depth: number } | null
  rooms: Array<{
    id: string
    name: string
    width: number
    depth: number
    height: number
    x: number
    z: number
    openings: Array<{
      type: 'door' | 'window'
      wall: 'north' | 'east' | 'south' | 'west'
      offset: number
      width: number
      /** 문의 경첩 쪽·열리는 쪽. 정하지 않은 문은 null */
      hinge: 'start' | 'end' | null
      swing: 'in' | 'out' | null
      /** 문 종류. 여닫이이거나 창이면 null */
      doorType: 'swing' | 'double' | 'sliding' | 'folding' | 'open' | null
    }>
    /** 벽 없이 이어진 옆방 ID. 없으면 빈 배열 */
    openTo: string[]
  }>
  furniture: Array<{
    id: string
    number: number
    kind:
      | 'sofa'
      | 'bed'
      | 'table'
      | 'desk'
      | 'chair'
      | 'wardrobe'
      | 'shelf'
      | 'tv'
      | 'fridge'
      | 'lamp'
      | 'plant'
      | 'rug'
      | 'box'
      | 'armchair'
      | 'dining'
      | 'nightstand'
      | 'drawer'
      | 'vanity'
      | 'mirror'
      | 'hanger'
      | 'curtain'
      | 'aircon'
      | 'washer'
      | 'shoerack'
    name: string
    status: 'OWNED' | 'PLANNED' | 'DISPOSAL'
    width: number
    depth: number
    height: number
    x: number
    z: number
    rotation: 0 | 90 | 180 | 270
    /** 사진으로 읽은 실물 색. 없으면 응답에서 빠지고 상태 색으로 그린다. */
    tone?:
      | 'white'
      | 'ivory'
      | 'beige'
      | 'lightwood'
      | 'wood'
      | 'darkwood'
      | 'gray'
      | 'charcoal'
      | 'black'
      | 'green'
      | 'blue'
      | 'pink'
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
