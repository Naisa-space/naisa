import type { DoorType, Furniture, Opening, Page, Room, Size, WallSide } from '../model/types'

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

/** 벽 두께 두 배 안에 있는 두 방은 맞닿은 것으로 본다. */
const TOUCH_DISTANCE = WALL_THICKNESS * 2

export const DOOR_TYPE_LABELS: Record<DoorType, string> = {
  swing: '여닫이문',
  double: '양여닫이문',
  sliding: '미닫이문(슬라이드)',
  folding: '접이문',
  open: '문 없는 출입구',
}

export const doorTypeOf = ({ doorType }: Pick<Opening, 'doorType'>): DoorType => doorType ?? 'swing'

/**
 * 문이 열리며 바닥을 쓰는 깊이(문 폭에 곱한다). 여닫이는 문 폭만큼, 양여닫이·접이문은 절반을 쓰고
 * 미닫이와 문 없는 출입구는 벽을 따라 열리거나 문짝이 없어 쓰지 않는다. 서버 PlacementRules와 같다.
 */
const DOOR_REACH: Record<DoorType, number> = {
  swing: 1,
  double: 0.5,
  sliding: 0,
  folding: 0.5,
  open: 0,
}

/** 두 방이 벽 없이 이어졌는지. 한쪽 방에만 적혀 있어도 이어진 것으로 본다. */
export const isOpenBetween = (a: Room, b: Room) =>
  a.id !== b.id && (!!a.openTo?.includes(b.id) || !!b.openTo?.includes(a.id))

export interface SharedEdge {
  /** room의 어느 벽인지 */
  side: WallSide
  /** room 벽을 따라 잰 맞닿은 구간(문·창 offset과 같은 기준) */
  from: number
  to: number
  /** 두 방 안쪽 면 사이 거리. 보통 벽 두께다. */
  gap: number
}

/** room이 other와 맞닿은 벽과 구간. 맞닿지 않으면 undefined */
export function sharedEdge(room: Room, other: Room): SharedEdge | undefined {
  const near = (distance: number) => Math.abs(distance) <= TOUCH_DISTANCE
  const rowFrom = Math.max(room.z, other.z)
  const rowTo = Math.min(room.z + room.depth, other.z + other.depth)
  if (rowTo > rowFrom) {
    const span = { from: rowFrom - room.z, to: rowTo - room.z }
    const east = other.x - room.x - room.width
    if (near(east)) return { side: 'east', ...span, gap: east }
    const west = room.x - other.x - other.width
    if (near(west)) return { side: 'west', ...span, gap: west }
  }
  const columnFrom = Math.max(room.x, other.x)
  const columnTo = Math.min(room.x + room.width, other.x + other.width)
  if (columnTo > columnFrom) {
    const span = { from: columnFrom - room.x, to: columnTo - room.x }
    const south = other.z - room.z - room.depth
    if (near(south)) return { side: 'south', ...span, gap: south }
    const north = room.z - other.z - other.depth
    if (near(north)) return { side: 'north', ...span, gap: north }
  }
  return undefined
}

/** room의 side 벽 가운데 옆방과 벽 없이 이어진 구간들 */
export function openSpans(room: Room, side: WallSide, rooms: readonly Room[]): [number, number][] {
  return rooms.flatMap((other): [number, number][] => {
    if (!isOpenBetween(room, other)) return []
    const edge = sharedEdge(room, other)
    return edge?.side === side ? [[edge.from, edge.to]] : []
  })
}

/** 맞닿은 경계의 벽 자리. 틈이 없으면 폭이 0이다. */
function edgeRect(room: Room, { side, from, to, gap }: SharedEdge): Rect {
  const width = Math.max(0, gap)
  const right = room.x + room.width
  const bottom = room.z + room.depth
  switch (side) {
    case 'east':
      return { left: right, right: right + width, top: room.z + from, bottom: room.z + to }
    case 'west':
      return { left: room.x - width, right: room.x, top: room.z + from, bottom: room.z + to }
    case 'south':
      return { left: room.x + from, right: room.x + to, top: bottom, bottom: bottom + width }
    case 'north':
      return { left: room.x + from, right: room.x + to, top: room.z - width, bottom: room.z }
  }
}

/** 벽 없이 이어진 두 방 사이의 바닥(원래 벽 자리). 2D 도면이 이 자리를 바닥색으로 칠한다. */
export function openStrips(rooms: readonly Room[]): Rect[] {
  return rooms.flatMap((room, index) =>
    rooms.slice(index + 1).flatMap((other) => {
      if (!isOpenBetween(room, other)) return []
      const edge = sharedEdge(room, other)
      return edge ? [edgeRect(room, edge)] : []
    }),
  )
}

/**
 * 벽 없이 이어진 방끼리 묶은 공간. 공간마다 방 사각형과 그 사이 바닥 사각형을 담는다.
 * 이어진 방이 없는 방은 혼자 한 공간이다.
 */
export function openSpaces(rooms: readonly Room[]): Rect[][] {
  const parent = rooms.map((_, index) => index)
  const find = (index: number): number =>
    parent[index] === index ? index : (parent[index] = find(parent[index]!))
  const strips: { index: number; rect: Rect }[] = []
  rooms.forEach((room, i) =>
    rooms.forEach((other, j) => {
      if (j <= i || !isOpenBetween(room, other)) return
      const edge = sharedEdge(room, other)
      if (!edge) return
      parent[find(j)] = find(i)
      strips.push({ index: i, rect: edgeRect(room, edge) })
    }),
  )
  const spaces = new Map<number, Rect[]>()
  rooms.forEach((room, index) => {
    const root = find(index)
    spaces.set(root, [...(spaces.get(root) ?? []), roomRect(room)])
  })
  for (const { index, rect } of strips) spaces.get(find(index))!.push(rect)
  return [...spaces.values()]
}

/** 사각형들을 합친 영역이 inner를 빈틈없이 덮는지 */
export function covers(rects: readonly Rect[], inner: Rect): boolean {
  if (rects.some((outer) => contains(outer, inner))) return true
  const cuts = (lo: number, hi: number, edges: number[]) =>
    [...new Set([lo, hi, ...edges.filter((value) => value > lo && value < hi)])].sort(
      (a, b) => a - b,
    )
  const xs = cuts(
    inner.left,
    inner.right,
    rects.flatMap(({ left, right }) => [left, right]),
  )
  const zs = cuts(
    inner.top,
    inner.bottom,
    rects.flatMap(({ top, bottom }) => [top, bottom]),
  )
  for (let i = 1; i < xs.length; i++)
    for (let j = 1; j < zs.length; j++) {
      const x = (xs[i - 1]! + xs[i]!) / 2
      const z = (zs[j - 1]! + zs[j]!) / 2
      if (
        !rects.some(
          (rect) => x >= rect.left && x <= rect.right && z >= rect.top && z <= rect.bottom,
        )
      )
        return false
    }
  return true
}

/**
 * 문이 지나가는 영역. 벽을 따라 문 폭, 벽에서 문 종류별 깊이(여닫이는 문 폭, 양여닫이·접이문은 절반)를 쓴다.
 * 안쪽으로 열리면 방 안, 바깥으로 열리면 벽 너머에 둔다. 미닫이·문 없는 출입구는 영역이 없다.
 * 서버 PlacementRules.doorAreas와 같은 규칙이다.
 */
export function doorAreas(room: Room): Rect[] {
  const rect = roomRect(room)
  return room.openings
    .filter(({ type }) => type === 'door')
    .flatMap((opening) => {
      const { wall, offset, width, swing } = opening
      const reach = width * DOOR_REACH[doorTypeOf(opening)]
      if (reach <= 0) return []
      const out = swing === 'out'
      const horizontal = wall === 'north' || wall === 'south'
      let left = rect.left
      let top = rect.top
      if (horizontal) left += offset
      else top += offset
      if (wall === 'north') top = out ? rect.top - WALL_THICKNESS - reach : rect.top
      if (wall === 'south') top = out ? rect.bottom + WALL_THICKNESS : rect.bottom - reach
      if (wall === 'west') left = out ? rect.left - WALL_THICKNESS - reach : rect.left
      if (wall === 'east') left = out ? rect.right + WALL_THICKNESS : rect.right - reach
      const [sizeX, sizeZ] = horizontal ? [width, reach] : [reach, width]
      return [{ left, top, right: left + sizeX, bottom: top + sizeZ }]
    })
}

const INWARD = { north: [0, 1], south: [0, -1], west: [1, 0], east: [-1, 0] } as const

interface PlanPoint {
  x: number
  z: number
}

/** 경첩(pivot)에서 normal 쪽으로 편 문짝 선과, 문짝 끝이 free 자리로 닫히며 지나는 호 */
function swingArc(pivot: PlanPoint, free: PlanPoint, [nx, nz]: [number, number]): string {
  const radius = Math.hypot(free.x - pivot.x, free.z - pivot.z)
  const tip = { x: pivot.x + nx * radius, z: pivot.z + nz * radius }
  // 경첩에서 본 문짝 끝 → 닫힌 자리의 회전 방향. 화면(y 아래) 기준으로 양수면 시계 방향이다.
  const cross = (tip.x - pivot.x) * (free.z - pivot.z) - (tip.z - pivot.z) * (free.x - pivot.x)
  return `M ${pivot.x} ${pivot.z} L ${tip.x} ${tip.z} A ${radius} ${radius} 0 0 ${cross > 0 ? 1 : 0} ${free.x} ${free.z}`
}

/** 문 표시(SVG path, 도면 mm). solid면 실선, 아니면 점선으로 그린다. 문 없는 출입구는 빈 문자열이다. */
export interface DoorSymbol {
  d: string
  solid: boolean
}

/**
 * 문 종류별 도면 기호.
 * - 여닫이: 경첩에서 문짝 끝까지 선과 문짝 끝이 지나는 1/4 호. 양여닫이는 양 끝에서 반 폭씩.
 * - 접이문: 경첩 쪽에 반 폭으로 접힌 두 짝(V자).
 * - 미닫이: 벽 두께 안에 앞뒤로 겹친 두 짝(실선).
 * 바깥으로 열리는 문은 벽 바깥 면에서 그린다.
 */
export function doorSymbol(room: Room, opening: Opening): DoorSymbol {
  const { wall, offset, width, hinge, swing } = opening
  const type = doorTypeOf(opening)
  const horizontal = wall === 'north' || wall === 'south'
  if (type === 'open') return { d: '', solid: true }
  if (type === 'sliding') {
    // 벽 두께 가운데 선에서 앞뒤로 조금씩 비켜 두 짝을 겹쳐 그린다.
    const center = {
      north: room.z - WALL_THICKNESS / 2,
      south: room.z + room.depth + WALL_THICKNESS / 2,
      west: room.x - WALL_THICKNESS / 2,
      east: room.x + room.width + WALL_THICKNESS / 2,
    }[wall]
    const shift = WALL_THICKNESS / 5
    const origin = horizontal ? room.x + offset : room.z + offset
    const leaf = (from: number, to: number, across: number) =>
      horizontal
        ? `M ${origin + from} ${center + across} L ${origin + to} ${center + across}`
        : `M ${center + across} ${origin + from} L ${center + across} ${origin + to}`
    return {
      d: `${leaf(0, width * 0.55, -shift)} ${leaf(width * 0.45, width, shift)}`,
      solid: true,
    }
  }
  const out = swing === 'out'
  const normal = INWARD[wall].map((value) => (out ? -value : value)) as [number, number]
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
  const middle = { x: (start.x + end.x) / 2, z: (start.z + end.z) / 2 }
  if (type === 'double')
    return {
      d: `${swingArc(start, middle, normal)} ${swingArc(end, middle, normal)}`,
      solid: false,
    }
  const [pivot, free] = hinge === 'end' ? [end, start] : [start, end]
  if (type === 'folding') {
    // 경첩 쪽 반 폭에 두 짝이 60도쯤 접힌 모양
    const along = { x: (free.x - pivot.x) / width, z: (free.z - pivot.z) / width }
    const depth = width * 0.433
    const apex = {
      x: pivot.x + along.x * (width / 4) + normal[0] * depth,
      z: pivot.z + along.z * (width / 4) + normal[1] * depth,
    }
    const fold = { x: pivot.x + along.x * (width / 2), z: pivot.z + along.z * (width / 2) }
    return {
      d: `M ${pivot.x} ${pivot.z} L ${apex.x} ${apex.z} L ${fold.x} ${fold.z}`,
      solid: false,
    }
  }
  return { d: swingArc(pivot, free, normal), solid: false }
}

/** 여닫이 문이 열리는 궤적(SVG path). 문 종류를 따르는 doorSymbol의 d와 같다. */
export const doorSwingPath = (room: Room, opening: Opening) => doorSymbol(room, opening).d

/**
 * 문 방향을 차례로 바꾼다. 여닫이·접이문: 안쪽·시작 → 안쪽·끝 → 바깥·끝 → 바깥·시작.
 * 양여닫이는 안쪽·바깥쪽만, 미닫이는 밀리는 쪽(시작·끝)만 바꾼다.
 */
export function nextDoorDirection(opening: Opening): Pick<Opening, 'hinge' | 'swing'> {
  const { hinge = 'start', swing = 'in' } = opening
  const type = doorTypeOf(opening)
  if (type === 'double') return { hinge, swing: swing === 'in' ? 'out' : 'in' }
  if (type === 'sliding') return { hinge: hinge === 'start' ? 'end' : 'start', swing }
  if (type === 'open') return { hinge, swing }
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
  // 벽 없이 이어진 방들은 한 공간으로 보고, 경계를 걸친 가구도 방 안으로 본다.
  const spaces = openSpaces(rooms)
  const doors = rooms.map((room) => ({ room, areas: doorAreas(room) }))
  const rects = new Map(furniture.map((item) => [item.id, footprint(item)]))

  for (const item of furniture) {
    const rect = rects.get(item.id)!
    const found: PlacementIssue[] = []

    if (!spaces.some((space) => covers(space, rect))) {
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
/** 벽에서 이 거리 안이면 벽에 딱 붙인다(mm). */
const WALL_SNAP = 150
/** 다른 가구 가장자리에서 이 거리 안이면 맞닿거나 줄을 맞춘다(mm). */
const FURNITURE_SNAP = 100
/** 반대 축으로 이만큼 넘게 떨어진 가구는 맞춤 대상으로 보지 않는다(mm). */
const FURNITURE_REACH = 1500

/** 가구를 붙인 기준선. axis가 x면 x = at인 세로선, z면 z = at인 가로선이고 from~to는 반대 축 범위다. */
export interface SnapGuide {
  axis: 'x' | 'z'
  at: number
  from: number
  to: number
  target: 'wall' | 'furniture'
}

interface SnapCandidate {
  delta: number
  at: number
  /** 맞춘 대상의 반대 축 범위. 안내선은 이 범위와 가구 범위를 합쳐 그린다. */
  span: [number, number]
  target: SnapGuide['target']
}

const gapBetween = (a0: number, a1: number, b0: number, b1: number) => Math.max(0, b0 - a1, a0 - b1)

/**
 * 가구를 놓을 자리를 정한다. 게임에서 가구를 놓듯 벽에 가까우면 벽에 딱 붙이고,
 * 같은 방의 다른 가구 가장자리에 가까우면 맞닿게(옆에 나란히) 하거나 같은 선에 맞춘다.
 * 축마다 가장 가까운 대상 하나에 맞추고, 맞출 대상이 없으면 50mm 간격에 맞춘다.
 */
export function snapFurniture(
  item: Furniture,
  rooms: readonly Room[],
  others: readonly Furniture[] = [],
): { x: number; z: number; guides: SnapGuide[] } {
  const room = findRoomAt(item, rooms)
  const rect = footprint(item)
  const bounds = room && roomRect(room)
  const neighbors = room
    ? others
        .filter((other) => other.id !== item.id && findRoomAt(other, rooms) === room)
        .map(footprint)
    : []

  const pick = (axis: 'x' | 'z'): SnapCandidate | undefined => {
    const [lo, hi] = axis === 'x' ? [rect.left, rect.right] : [rect.top, rect.bottom]
    const [crossLo, crossHi] = axis === 'x' ? [rect.top, rect.bottom] : [rect.left, rect.right]
    const found: SnapCandidate[] = []
    if (bounds) {
      const [near, far] = axis === 'x' ? [bounds.left, bounds.right] : [bounds.top, bounds.bottom]
      const span: [number, number] =
        axis === 'x' ? [bounds.top, bounds.bottom] : [bounds.left, bounds.right]
      for (const [edge, wall] of [
        [lo, near],
        [hi, far],
      ] as const) {
        if (Math.abs(wall - edge) < WALL_SNAP)
          found.push({ delta: wall - edge, at: wall, span, target: 'wall' })
      }
    }
    for (const other of neighbors) {
      const [oLo, oHi] = axis === 'x' ? [other.left, other.right] : [other.top, other.bottom]
      const [cLo, cHi] = axis === 'x' ? [other.top, other.bottom] : [other.left, other.right]
      if (gapBetween(crossLo, crossHi, cLo, cHi) > FURNITURE_REACH) continue
      // 맞닿기(내 왼쪽 = 상대 오른쪽 등)와 줄 맞추기(같은 쪽 가장자리)
      for (const [edge, line] of [
        [lo, oHi],
        [hi, oLo],
        [lo, oLo],
        [hi, oHi],
      ] as const) {
        if (Math.abs(line - edge) < FURNITURE_SNAP)
          found.push({ delta: line - edge, at: line, span: [cLo, cHi], target: 'furniture' })
      }
    }
    // 가장 가까운 대상. 거리가 같으면 벽을 먼저 본다.
    return found.sort(
      (a, b) =>
        Math.abs(a.delta) - Math.abs(b.delta) ||
        Number(a.target === 'furniture') - Number(b.target === 'furniture'),
    )[0]
  }

  const snapX = pick('x')
  const snapZ = pick('z')
  const x = snapX ? item.x + snapX.delta : Math.round(item.x / GRID) * GRID
  const z = snapZ ? item.z + snapZ.delta : Math.round(item.z / GRID) * GRID
  const placed = footprint({ ...item, x, z })
  const guides: SnapGuide[] = []
  if (snapX)
    guides.push({
      axis: 'x',
      at: snapX.at,
      from: Math.min(placed.top, snapX.span[0]),
      to: Math.max(placed.bottom, snapX.span[1]),
      target: snapX.target,
    })
  if (snapZ)
    guides.push({
      axis: 'z',
      at: snapZ.at,
      from: Math.min(placed.left, snapZ.span[0]),
      to: Math.max(placed.right, snapZ.span[1]),
      target: snapZ.target,
    })
  return { x, z, guides }
}

/** 50mm 간격에 맞추고, 벽이나 다른 가구 가까이에서는 딱 붙인다. */
export function snapPosition(
  item: Furniture,
  rooms: readonly Room[],
  others: readonly Furniture[] = [],
): { x: number; z: number } {
  const { x, z } = snapFurniture(item, rooms, others)
  return { x, z }
}

/** 돌린 가구가 벽을 넘지 않게 방 안으로 밀어 넣는다. 방보다 크면 그대로 둔다. */
export function keepInRoom(item: Furniture, rooms: readonly Room[]): { x: number; z: number } {
  const room = findRoomAt(item, rooms)
  if (!room) return { x: item.x, z: item.z }
  const rect = footprint(item)
  // 이어진 공간 안에 들어 있으면 경계를 걸쳐도 그대로 둔다.
  if (openSpaces(rooms).some((space) => covers(space, rect))) return { x: item.x, z: item.z }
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
