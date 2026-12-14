import type { Furniture, Page, Room, Size } from '../model/types'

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

/** 안쪽으로 열리는 문이 지나가는 영역(문 폭의 정사각형으로 본다) */
export function doorAreas(room: Room): Rect[] {
  const rect = roomRect(room)
  return room.openings
    .filter(({ type }) => type === 'door')
    .map(({ wall, offset, width }) => {
      let left = rect.left
      let top = rect.top
      if (wall === 'north' || wall === 'south') left += offset
      else top += offset
      if (wall === 'south') top = rect.bottom - width
      if (wall === 'east') left = rect.right - width
      return { left, top, right: left + width, bottom: top + width }
    })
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
