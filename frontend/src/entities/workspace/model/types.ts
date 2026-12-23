import type { Wallpaper } from './wallpaper'

/** 길이는 모두 mm. 평면 좌표는 x(오른쪽 +), z(아래쪽 +)이고 가구 x·z는 중심점이다. */
export type FurnitureStatus = 'OWNED' | 'PLANNED' | 'DISPOSAL'
/** 실물 색을 정해진 단계로 고른 것. 사진으로 넣은 가구에 있다(서버 FurnitureSpec.TONES와 같은 목록). */
export const FURNITURE_TONE_IDS = [
  'white',
  'ivory',
  'beige',
  'lightwood',
  'wood',
  'darkwood',
  'gray',
  'charcoal',
  'black',
  'green',
  'blue',
  'pink',
] as const
export type FurnitureTone = (typeof FURNITURE_TONE_IDS)[number]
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
  /** 실물 색. 있으면 3D가 보유 상태 색 대신 이 색을 쓴다. */
  tone?: FurnitureTone
}

export interface Opening {
  type: 'door' | 'window'
  wall: WallSide
  /** 벽의 왼쪽(세로 벽은 위쪽) 끝에서 떨어진 거리 */
  offset: number
  width: number
  /** 문의 경첩 쪽. start는 offset 쪽 끝, end는 반대쪽 끝. 없으면 start */
  hinge?: DoorHinge
  /** 문이 열리는 쪽. in은 이 방 안쪽, out은 벽 바깥쪽. 없으면 in */
  swing?: DoorSwing
  /** 문 종류. 없으면 여닫이(swing). 미닫이는 hinge 쪽으로 밀려 열린다. */
  doorType?: DoorType
}

export type DoorHinge = 'start' | 'end'
export type DoorSwing = 'in' | 'out'
/**
 * swing 여닫이, double 양여닫이, sliding 미닫이(슬라이드), folding 접이문, open 문 없는 출입구.
 * 서버 PageContent.Opening.DOOR_TYPES와 같은 목록이다.
 */
export const DOOR_TYPES = ['swing', 'double', 'sliding', 'folding', 'open'] as const
export type DoorType = (typeof DOOR_TYPES)[number]

/** 벽에 붙은 콘센트. 위치는 문·창처럼 벽의 왼쪽(세로 벽은 위쪽) 끝에서 잰다. */
export interface Outlet {
  wall: WallSide
  offset: number
}

export interface Room extends Size {
  id: string
  name: string
  /** 원래 공간 종류(방, 욕실, 주방…). 평면도 인식이나 이름 바꾸기에서 남긴다. 이름이 바뀌어도 무슨 공간인지 보여 준다. */
  type?: string
  /** 방 안쪽 왼쪽 위 모서리 */
  x: number
  z: number
  openings: Opening[]
  /** 넣은 콘센트. 넣지 않은 방은 없다. */
  outlets?: Outlet[]
  /**
   * 벽 없이 이어진 옆방 ID. ㄱ자·+자 거실처럼 사각형 여러 개로 나눈 한 공간이면 맞닿은 경계에 벽을 세우지 않는다.
   * 어느 한쪽 방에만 적혀 있어도 이어진 것으로 본다. 맞닿지 않은 방이면 무시한다.
   */
  openTo?: string[]
}

/** 등록한 평면도 이미지. 왼쪽 위가 도면 좌표 (0, 0)이고 크기는 축척을 반영한 mm다. */
export interface FloorPlan {
  imageId: string
  width: number
  depth: number
}

/** 같은 집의 배치안 하나. 페이지끼리는 서로 영향을 주지 않는다. */
export interface Page {
  id: string
  name: string
  wallpaper: Wallpaper
  /** 이미지로 등록했을 때만 있다. 이때 방은 이미지에 그린 자리를 유지한다. */
  floorPlan?: FloorPlan
  /** 실제 북쪽 방향. 도면 위쪽에서 시계 방향 각도(0~359°). 정하지 않았으면 위쪽이 북쪽이다. */
  north?: number
  /** 페이지 메모. AI 추천안으로 만든 페이지에는 추천 요약과 가구별 이유가 들어간다. */
  note?: string
  rooms: Room[]
  furniture: Furniture[]
}

/** 이사 갈 집 하나. 다른 집은 다른 워크스페이스로 만든다. */
export interface Workspace {
  id: string
  name: string
  createdAt: string
  updatedAt: string
  /** 항상 하나 이상이다. */
  pages: Page[]
}

/** 어느 시점의 모든 페이지. 이후 작업을 바꿔도 변하지 않는다. */
/**
 * 버전 기록의 한 항목. 함께 편집하는 워크스페이스는 서버에, 나머지는 이 브라우저에 둔다.
 * 서버 버전은 목록에 페이지가 없고 열 때 받는다.
 */
export interface WorkspaceVersion {
  id: string
  workspaceId: string
  /** 자동으로 남긴 버전은 빈 문자열 */
  name: string
  createdAt: string
  pageCount: number
  pages?: Page[]
  /** 저장한 사람. 서버 버전만 있다. */
  savedBy?: string
  /** 서버로 옮긴 워크스페이스에서, 옮기기 전 이 브라우저에만 남은 버전 */
  local?: boolean
}

/** 페이지까지 받은 버전. 미리 보고 복원할 수 있다. */
export type LoadedVersion = WorkspaceVersion & { pages: Page[] }

export const FURNITURE_STATUS_LABEL: Record<FurnitureStatus, string> = {
  OWNED: '기존 가구',
  PLANNED: '구매 예정',
  DISPOSAL: '처분 예정',
}
