/** 길이는 모두 mm. 평면 좌표는 x(오른쪽 +), z(아래쪽 +)이고 가구 x·z는 중심점이다. */
export type FurnitureStatus = 'OWNED' | 'PLANNED' | 'DISPOSAL'
/** 위에서 봤을 때 시계 방향 각도. 0이면 정면이 아래쪽(+z)을 본다. */
export type Rotation = 0 | 90 | 180 | 270
export type WallSide = 'north' | 'east' | 'south' | 'west'

export type FurnitureKind =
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

export interface Size {
  width: number
  depth: number
  height: number
}

export interface Furniture extends Size {
  id: string
  /** 도면과 목록에 같이 표시하는 번호(01, 02 …) */
  number: number
  kind: FurnitureKind
  name: string
  status: FurnitureStatus
  x: number
  z: number
  rotation: Rotation
}

export interface Opening {
  type: 'door' | 'window'
  wall: WallSide
  /** 벽의 왼쪽(세로 벽은 위쪽) 끝에서 떨어진 거리 */
  offset: number
  width: number
}

export interface Room extends Size {
  id: string
  name: string
  /** 방 안쪽 왼쪽 위 모서리 */
  x: number
  z: number
  openings: Opening[]
}

/** 등록한 평면도 이미지. 왼쪽 위가 도면 좌표 (0, 0)이고 크기는 축척을 반영한 mm다. */
export interface FloorPlan {
  imageId: string
  width: number
  depth: number
}

export interface Workspace {
  id: string
  name: string
  createdAt: string
  updatedAt: string
  /** 이미지로 등록했을 때만 있다. 이때 방은 이미지에 그린 자리를 유지한다. */
  floorPlan?: FloorPlan
  rooms: Room[]
  furniture: Furniture[]
}

export const FURNITURE_STATUS_LABEL: Record<FurnitureStatus, string> = {
  OWNED: '기존 가구',
  PLANNED: '구매 예정',
  DISPOSAL: '처분 예정',
}
