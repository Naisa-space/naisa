import type { Furniture, Opening, Page, Room, Size } from '../model/types'

export const WALL_THICKNESS = 120
/** 러그처럼 위에 다른 가구를 올릴 수 있는 높이 */
const FLAT_HEIGHT = 30

export interface Rect {
  left: number
  top: number
  right: number
  bottom: number
}

export interface PlacementIssue {
  type: 'collision' | 'door'
  message: string
}

export const formatNumber = (number: number) => String(number).padStart(2, '0')

export const formatSize = ({ width, depth, height }: Size) =>
  `${[width, depth, height].map((value) => value.toLocaleString('ko-KR')).join(' × ')} mm`

/** 회전까지 반영한, 바닥에서 차지하는 영역 */
export function footprint(item: Furniture): Rect {
  const turned = item.rotation % 180 !== 0
  const width = turned ? item.depth : item.width
  const depth = turned ? item.width : item.depth
  return {
    left: item.x - width / 2,
    right: item.x + width / 2,
    top: item.z - depth / 2,
    bottom: item.z + depth / 2,
  }
}

const roomRect = (room: Room): Rect => ({
  left: room.x,
  top: room.z,
  right: room.x + room.width,
  bottom: room.z + room.depth,
})

/** 맞닿는 것은 허용하고 겹칠 때만 true */
const overlaps = (a: Rect, b: Rect) =>
  a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

const contains = (outer: Rect, inner: Rect) =>
  inner.left >= outer.left &&
  inner.right <= outer.right &&
  inner.top >= outer.top &&
  inner.bottom <= outer.bottom

/**
 * 문이 지나가는 영역(문 폭의 정사각형으로 본다). 안쪽으로 열리면 방 안, 바깥으로 열리면 벽 너머에 둔다.
 * 서버 PlacementRules.doorAreas와 같은 규칙이다.
 */
export function doorAreas(room: Room): Rect[] {
  const rect = roomRect(room)
  return room.openings
    .filter(({ type }) => type === 'door')
    .map(({ wall, offset, width, swing }) => {
      const out = swing === 'out'
      let left = rect.left
      let top = rect.top
      if (wall === 'north' || wall === 'south') left += offset
      else top += offset
      if (wall === 'north') top = out ? rect.top - WALL_THICKNESS - width : rect.top
      if (wall === 'south') top = out ? rect.bottom + WALL_THICKNESS : rect.bottom - width
      if (wall === 'west') left = out ? rect.left - WALL_THICKNESS - width : rect.left
      if (wall === 'east') left = out ? rect.right + WALL_THICKNESS : rect.right - width
      return { left, top, right: left + width, bottom: top + width }
    })
}

const INWARD = { north: [0, 1], south: [0, -1], west: [1, 0], east: [-1, 0] } as const

/**
 * 문이 열리는 궤적(SVG path, 도면 mm). 경첩에서 문짝 끝까지 선을 긋고, 문짝 끝이 지나는 호를 그린다.
 * 바깥으로 열리는 문은 벽 바깥 면에서 그린다.
 */
export function doorSwingPath(room: Room, { wall, offset, width, hinge, swing }: Opening): string {
  const out = swing === 'out'
  const [nx, nz] = INWARD[wall].map((value) => (out ? -value : value)) as [number, number]
  const horizontal = wall === 'north' || wall === 'south'
  const face = out ? WALL_THICKNESS : 0
  // 벽 면 위의 문 양 끝
  const x = horizontal
    ? room.x + offset
    : wall === 'west'
      ? room.x - face
      : room.x + room.width + face
  const z = horizontal
    ? wall === 'north'
      ? room.z - face
      : room.z + room.depth + face
    : room.z + offset
  const start = { x, z }
  const end = horizontal ? { x: x + width, z } : { x, z: z + width }
  const [pivot, free] = hinge === 'end' ? [end, start] : [start, end]
  const tip = { x: pivot.x + nx * width, z: pivot.z + nz * width }
  // 경첩에서 본 문짝 끝 → 닫힌 자리의 회전 방향. 화면(y 아래) 기준으로 양수면 시계 방향이다.
  const cross = (tip.x - pivot.x) * (free.z - pivot.z) - (tip.z - pivot.z) * (free.x - pivot.x)
  return `M ${pivot.x} ${pivot.z} L ${tip.x} ${tip.z} A ${width} ${width} 0 0 ${cross > 0 ? 1 : 0} ${free.x} ${free.z}`
}

/** 문 방향을 차례로 바꾼다: 안쪽·시작 → 안쪽·끝 → 바깥·끝 → 바깥·시작 */
export function nextDoorDirection({
  hinge = 'start',
  swing = 'in',
}: Opening): Pick<Opening, 'hinge' | 'swing'> {
  if (swing === 'in')
    return hinge === 'start' ? { hinge: 'end', swing: 'in' } : { hinge: 'end', swing: 'out' }
  return hinge === 'end' ? { hinge: 'start', swing: 'out' } : { hinge: 'start', swing: 'in' }
}

/**
 * 가구 ID별 간섭 목록. 저장을 막지 않고 안내에만 쓴다.
 * 서버(PlacementRules)도 같은 규칙으로 남이사 AI에 간섭을 알려 준다. 규칙을 바꾸면 두 곳을 함께 바꾸고
 * backend/src/test/resources/placement-issues.json으로 같이 검사한다.
 */
export function findPlacementIssues({
  rooms,
  furniture,
}: Pick<Page, 'rooms' | 'furniture'>): Map<string, PlacementIssue[]> {
  const issues = new Map<string, PlacementIssue[]>()
  // 끄는 동안 매번 모든 가구 쌍을 본다. 가구 100개면 쌍마다 영역을 다시 구하는 비용이 커서 한 번씩만 구한다.
  const roomRects = rooms.map(roomRect)
  const doors = rooms.map((room) => ({ room, areas: doorAreas(room) }))
  const rects = new Map(furniture.map((item) => [item.id, footprint(item)]))

  for (const item of furniture) {
    const rect = rects.get(item.id)!
    const found: PlacementIssue[] = []

    if (!roomRects.some((outer) => contains(outer, rect))) {
      found.push({ type: 'collision', message: '벽과 겹치거나 방 밖에 있어요' })
    }
    if (item.height > FLAT_HEIGHT) {
      for (const other of furniture) {
        if (other.id === item.id || other.height <= FLAT_HEIGHT) continue
        if (overlaps(rect, rects.get(other.id)!)) {
          found.push({
            type: 'collision',
            message: `${formatNumber(other.number)} ${other.name} 자리와 겹쳐요`,
          })
        }
      }
      const blocked = doors.find(({ areas }) => areas.some((area) => overlaps(area, rect)))?.room
      if (blocked) found.push({ type: 'door', message: `${blocked.name} 문이 열리는 자리예요` })
    }
    if (found.length) issues.set(item.id, found)
  }
  return issues
}

export function planBounds(rooms: readonly Room[]): Rect {
  const rects = rooms.map(roomRect)
  return {
    left: Math.min(...rects.map(({ left }) => left)),
    top: Math.min(...rects.map(({ top }) => top)),
    right: Math.max(...rects.map(({ right }) => right)),
    bottom: Math.max(...rects.map(({ bottom }) => bottom)),
  }
}

const GRID = 50
const WALL_SNAP = 90

/** 50mm 간격에 맞추고, 벽 가까이에서는 벽에 딱 붙인다. */
export function snapPosition(item: Furniture, rooms: readonly Room[]): { x: number; z: number } {
  const room = findRoomAt(item, rooms)
  const rect = footprint(item)
  const snap = (value: number, start: number, end: number, near?: number, far?: number) => {
    if (near !== undefined && Math.abs(start - near) < WALL_SNAP) return value + near - start
    if (far !== undefined && Math.abs(end - far) < WALL_SNAP) return value + far - end
    return Math.round(value / GRID) * GRID
  }
  const bounds = room && roomRect(room)
  return {
    x: snap(item.x, rect.left, rect.right, bounds?.left, bounds?.right),
    z: snap(item.z, rect.top, rect.bottom, bounds?.top, bounds?.bottom),
  }
}

/** 돌린 가구가 벽을 넘지 않게 방 안으로 밀어 넣는다. 방보다 크면 그대로 둔다. */
export function keepInRoom(item: Furniture, rooms: readonly Room[]): { x: number; z: number } {
  const room = findRoomAt(item, rooms)
  if (!room) return { x: item.x, z: item.z }
  const rect = footprint(item)
  const clamp = (value: number, size: number, start: number, length: number) =>
    size > length ? value : Math.min(Math.max(value, start + size / 2), start + length - size / 2)
  return {
    x: clamp(item.x, rect.right - rect.left, room.x, room.width),
    z: clamp(item.z, rect.bottom - rect.top, room.z, room.depth),
  }
}

export const findRoomAt = ({ x, z }: { x: number; z: number }, rooms: readonly Room[]) =>
  rooms.find(
    (room) => x >= room.x && x <= room.x + room.width && z >= room.z && z <= room.z + room.depth,
  )
