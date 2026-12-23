import type {
  Furniture,
  FurnitureKind,
  Opening,
  Outlet,
  Page,
  Room,
  WallSide,
} from '../model/types'
import { footprint, isOpenBetween, type Rect, sharedEdge, WALL_THICKNESS } from './geometry'

/** 격자 한 칸(mm). 통로 폭은 이 간격만큼 오차가 있다. */
const CELL = 50
/** 이보다 좁으면 사람이 지나가지 못한다고 본다(어깨너비 약 45cm + 여유). */
export const PASS_WIDTH = 600
/** 이보다 좁으면 지나갈 수는 있지만 물건을 들고 다니기 불편하다. */
export const COMFORT_WIDTH = 800
/** 가전 전원선 길이로 흔히 쓰는 값 */
export const CORD_LENGTH = 1500
/** 러그처럼 위로 걸어 다닐 수 있는 높이 */
const FLAT_HEIGHT = 30

/** 전기가 필요한 가구 */
const POWERED = new Set<FurnitureKind>(['tv', 'fridge', 'washer', 'aircon', 'lamp'])
/** 정면에 서서 쓰는 가구. 앞에 설 자리가 있어야 한다. */
const USED_FROM_FRONT = new Set<FurnitureKind>([
  'sofa',
  'wardrobe',
  'fridge',
  'washer',
  'drawer',
  'shoerack',
  'vanity',
  'desk',
])
/** 어느 쪽에서든 다가가면 되는 가구 */
const USED_FROM_ANY_SIDE = new Set<FurnitureKind>(['bed'])

const WALL_NAME: Record<WallSide, string> = {
  north: '북쪽',
  east: '동쪽',
  south: '남쪽',
  west: '서쪽',
}
const OPPOSITE: Record<WallSide, WallSide> = {
  north: 'south',
  south: 'north',
  east: 'west',
  west: 'east',
}

export interface LivingIssue {
  type: 'blocked' | 'narrow' | 'access' | 'power'
  message: string
}

export interface Point {
  x: number
  z: number
}

/** 방 안에서 문과 문을 잇는 길. narrow[i]는 points[i]에서 points[i + 1]까지가 좁은지 */
export interface LivingPath {
  roomId: string
  points: Point[]
  narrow: boolean[]
}

export interface LivingReport {
  /** 가구 ID별 안내 */
  furniture: Map<string, LivingIssue[]>
  /** 방 ID별 안내 */
  rooms: Map<string, LivingIssue[]>
  paths: LivingPath[]
  /** 콘센트를 하나라도 넣었는지. 넣지 않았으면 콘센트 거리를 따지지 않는다. */
  checksPower: boolean
}

/** 방의 문 자리. 옆방이 같은 벽에 낸 문도 포함한다. */
interface Doorway {
  wall: WallSide
  /** 벽 시작점에서 문 시작까지 */
  from: number
  to: number
  name: string
}

const roomRect = (room: Room): Rect => ({
  left: room.x,
  top: room.z,
  right: room.x + room.width,
  bottom: room.z + room.depth,
})

const wallLength = (room: Room, wall: WallSide) =>
  wall === 'north' || wall === 'south' ? room.width : room.depth

/** 이 방과 그 벽으로 맞닿은 옆방(벽 두께 두 배 안쪽) */
function touches(room: Room, other: Room, wall: WallSide) {
  const near = (distance: number) => Math.abs(distance) <= WALL_THICKNESS * 2
  const sameRow = other.z < room.z + room.depth && room.z < other.z + other.depth
  const sameColumn = other.x < room.x + room.width && room.x < other.x + other.width
  switch (wall) {
    case 'east':
      return sameRow && near(other.x - room.x - room.width)
    case 'west':
      return sameRow && near(room.x - other.x - other.width)
    case 'south':
      return sameColumn && near(other.z - room.z - room.depth)
    case 'north':
      return sameColumn && near(room.z - other.z - other.depth)
  }
}

function doorwaysOf(room: Room, rooms: readonly Room[]): Doorway[] {
  const own = room.openings
    .filter(({ type }) => type === 'door')
    .map(({ wall, offset, width }) => {
      const neighbor = rooms.find((other) => other.id !== room.id && touches(room, other, wall))
      return {
        wall,
        from: offset,
        to: offset + width,
        name: neighbor ? `${neighbor.name} 쪽 문` : `${WALL_NAME[wall]} 문`,
      }
    })
  // 방 사이 문은 한쪽 방에만 들어 있을 수 있다. 옆방이 낸 문도 이 방의 문으로 본다.
  const shared = rooms.flatMap((other) => {
    if (other.id === room.id) return []
    return other.openings
      .filter((opening): opening is Opening => opening.type === 'door')
      .flatMap(({ wall, offset, width }) => {
        const side = OPPOSITE[wall]
        if (!touches(room, other, side)) return []
        const horizontal = side === 'north' || side === 'south'
        const start = offset + (horizontal ? other.x - room.x : other.z - room.z)
        const from = Math.max(0, start)
        const to = Math.min(wallLength(room, side), start + width)
        const known = own.some((door) => door.wall === side && door.from < to && from < door.to)
        return to > from && !known ? [{ wall: side, from, to, name: `${other.name} 쪽 문` }] : []
      })
  })
  // 벽 없이 이어진 옆방과의 경계는 통째로 드나드는 곳이다.
  const open = rooms.flatMap((other): Doorway[] => {
    if (!isOpenBetween(room, other)) return []
    const edge = sharedEdge(room, other)
    return edge
      ? [{ wall: edge.side, from: edge.from, to: edge.to, name: `${other.name} 쪽으로 트인 곳` }]
      : []
  })
  return [...own, ...shared, ...open]
}

/** 점에서 사각형까지 거리. 안에 있으면 0 */
function distanceToRect({ x, z }: Point, rect: Rect) {
  const dx = Math.max(rect.left - x, 0, x - rect.right)
  const dz = Math.max(rect.top - z, 0, z - rect.bottom)
  return Math.hypot(dx, dz)
}

export function outletPoint(room: Room, { wall, offset }: Outlet): Point {
  switch (wall) {
    case 'north':
      return { x: room.x + offset, z: room.z }
    case 'south':
      return { x: room.x + offset, z: room.z + room.depth }
    case 'west':
      return { x: room.x, z: room.z + offset }
    case 'east':
      return { x: room.x + room.width, z: room.z + offset }
  }
}

/** 방 하나의 격자. clearance는 칸 중심에서 가장 가까운 가구·벽까지 거리 */
interface Grid {
  room: Room
  columns: number
  rows: number
  clearance: Float32Array
  center: (index: number) => Point
}

function buildGrid(room: Room, obstacles: readonly Rect[], doorways: readonly Doorway[]): Grid {
  const columns = Math.max(1, Math.ceil(room.width / CELL))
  const rows = Math.max(1, Math.ceil(room.depth / CELL))
  const clearance = new Float32Array(columns * rows)
  const center = (index: number) => ({
    x: room.x + ((index % columns) + 0.5) * CELL,
    z: room.z + (Math.floor(index / columns) + 0.5) * CELL,
  })
  // 문틀 모서리까지 재면 폭 75cm 문이 모두 좁은 통로가 된다. 문 폭은 문 자체로 정해지므로 벽은 수직 거리만 잰다.
  // 칸마다 문을 찾으면 느려서, 열·행마다 그 줄이 문 자리인지 먼저 구한다.
  const opened = (wall: WallSide, count: number) =>
    Array.from({ length: count }, (_, i) => {
      const along = (i + 0.5) * CELL
      return doorways.some((door) => door.wall === wall && along >= door.from && along <= door.to)
    })
  const north = opened('north', columns)
  const south = opened('south', columns)
  const west = opened('west', rows)
  const east = opened('east', rows)
  for (let row = 0; row < rows; row++) {
    const alongZ = (row + 0.5) * CELL
    for (let column = 0; column < columns; column++) {
      const alongX = (column + 0.5) * CELL
      let nearest = Infinity
      if (!north[column]) nearest = alongZ
      if (!south[column]) nearest = Math.min(nearest, room.depth - alongZ)
      if (!west[row]) nearest = Math.min(nearest, alongX)
      if (!east[row]) nearest = Math.min(nearest, room.width - alongX)
      clearance[row * columns + column] = nearest
    }
  }
  // 판단에 쓰는 거리는 COMFORT_WIDTH / 2까지다. 그보다 먼 칸은 가구가 영향을 주지 않으므로
  // 가구마다 그 거리만큼 넓힌 영역의 칸만 고친다(모든 칸 × 모든 가구를 재면 가구 100개에 26ms).
  const reach = COMFORT_WIDTH / 2
  for (const rect of obstacles) {
    const [first, last, top, bottom] = cellRange(room, columns, rows, {
      left: rect.left - reach,
      right: rect.right + reach,
      top: rect.top - reach,
      bottom: rect.bottom + reach,
    })
    for (let row = top; row <= bottom; row++) {
      const z = room.z + (row + 0.5) * CELL
      const dz = Math.max(rect.top - z, 0, z - rect.bottom)
      for (let column = first; column <= last; column++) {
        const x = room.x + (column + 0.5) * CELL
        const dx = Math.max(rect.left - x, 0, x - rect.right)
        const index = row * columns + column
        const distance = Math.sqrt(dx * dx + dz * dz)
        if (distance < clearance[index]!) clearance[index] = distance
      }
    }
  }
  return { room, columns, rows, clearance, center }
}

/** 사각형과 겹치는 칸의 열·행 범위 [첫 열, 끝 열, 첫 행, 끝 행]. 겹치지 않으면 끝이 처음보다 작다. */
function cellRange(
  room: Room,
  columns: number,
  rows: number,
  rect: Rect,
): [number, number, number, number] {
  const clamp = (value: number, max: number) => Math.min(Math.max(value, 0), max)
  return [
    clamp(Math.floor((rect.left - room.x) / CELL), columns - 1),
    clamp(Math.ceil((rect.right - room.x) / CELL) - 1, columns - 1),
    clamp(Math.floor((rect.top - room.z) / CELL), rows - 1),
    clamp(Math.ceil((rect.bottom - room.z) / CELL) - 1, rows - 1),
  ]
}

/** 폭 width인 사람이 칸 중심에 설 수 있는지. 격자 오차만큼 너그럽게 본다. */
const fits = (grid: Grid, index: number, width: number) =>
  grid.clearance[index]! >= width / 2 - CELL / 2

/** 문 바로 안쪽 칸 */
function entranceCells(grid: Grid, door: Doorway): number[] {
  const { columns, rows } = grid
  const cells: number[] = []
  const first = Math.floor(door.from / CELL)
  const last = Math.min(
    Math.ceil(door.to / CELL) - 1,
    (door.wall === 'north' || door.wall === 'south' ? columns : rows) - 1,
  )
  for (let along = Math.max(0, first); along <= last; along++) {
    switch (door.wall) {
      case 'north':
        cells.push(along)
        break
      case 'south':
        cells.push((rows - 1) * columns + along)
        break
      case 'west':
        cells.push(along * columns)
        break
      case 'east':
        cells.push(along * columns + columns - 1)
        break
    }
  }
  return cells
}

function neighbors(grid: Grid, index: number): number[] {
  const { columns, rows } = grid
  const column = index % columns
  const row = Math.floor(index / columns)
  const result: number[] = []
  if (column > 0) result.push(index - 1)
  if (column < columns - 1) result.push(index + 1)
  if (row > 0) result.push(index - columns)
  if (row < rows - 1) result.push(index + columns)
  return result
}

/** width가 지나갈 수 있는 칸을 starts에서 넓혀 간다. 이전 칸을 돌려줘 길을 되짚을 수 있다. */
function spread(grid: Grid, starts: readonly number[], width: number): Int32Array {
  const previous = new Int32Array(grid.clearance.length).fill(-2)
  const queue: number[] = []
  for (const start of starts) {
    if (fits(grid, start, width) && previous[start] === -2) {
      previous[start] = -1
      queue.push(start)
    }
  }
  for (let head = 0; head < queue.length; head++) {
    const current = queue[head]!
    for (const next of neighbors(grid, current)) {
      if (previous[next] !== -2 || !fits(grid, next, width)) continue
      previous[next] = current
      queue.push(next)
    }
  }
  return previous
}

/** 같은 방향으로 이어진 칸은 한 선분으로 합친다. */
function toPath(grid: Grid, cells: readonly number[]): { points: Point[]; narrow: boolean[] } {
  const points: Point[] = []
  const narrow: boolean[] = []
  const wide = (index: number) => fits(grid, index, COMFORT_WIDTH)
  for (let i = 0; i < cells.length; i++) {
    const cell = cells[i]!
    const point = grid.center(cell)
    const last = points.at(-1)
    const before = points.at(-2)
    const segmentNarrow = i > 0 && (!wide(cell) || !wide(cells[i - 1]!))
    const sameLine =
      last &&
      before &&
      narrow.at(-1) === segmentNarrow &&
      (before.x === last.x ? last.x === point.x : before.z === last.z && last.z === point.z)
    if (sameLine) points[points.length - 1] = point
    else {
      if (i > 0) narrow.push(segmentNarrow)
      points.push(point)
    }
  }
  return { points, narrow }
}

function trace(previous: Int32Array, end: number): number[] {
  const cells: number[] = []
  for (let cell = end; cell >= 0; cell = previous[cell]!) cells.push(cell)
  return cells.reverse()
}

/** 가구 앞(또는 둘레)에서 사람이 서는 자리: 가구에서 25~45cm 떨어진 띠 */
function standingArea(item: Furniture, rect: Rect): Rect[] {
  const near = 250
  const far = 450
  const bands: Record<WallSide, Rect> = {
    south: {
      left: rect.left,
      right: rect.right,
      top: rect.bottom + near,
      bottom: rect.bottom + far,
    },
    north: { left: rect.left, right: rect.right, top: rect.top - far, bottom: rect.top - near },
    east: { left: rect.right + near, right: rect.right + far, top: rect.top, bottom: rect.bottom },
    west: { left: rect.left - far, right: rect.left - near, top: rect.top, bottom: rect.bottom },
  }
  if (USED_FROM_ANY_SIDE.has(item.kind)) return Object.values(bands)
  // 회전 0이면 정면이 아래(+z, 남쪽)를 본다. 시계 방향으로 돈다.
  const front: Record<Furniture['rotation'], WallSide> = {
    0: 'south',
    90: 'west',
    180: 'north',
    270: 'east',
  }
  return [bands[front[item.rotation]]]
}

const insideRect = ({ x, z }: Point, rect: Rect) =>
  x >= rect.left && x <= rect.right && z >= rect.top && z <= rect.bottom

const inRoom = (room: Room, { x, z }: Point) =>
  x >= room.x && x <= room.x + room.width && z >= room.z && z <= room.z + room.depth

function push<T>(map: Map<string, T[]>, key: string, value: T) {
  const list = map.get(key)
  if (list) list.push(value)
  else map.set(key, [value])
}

const meters = (mm: number) => `${(mm / 1000).toFixed(1)}m`

/**
 * 가구를 놓은 뒤 지나다니고 쓸 수 있는지 살핀다. 저장을 막지 않고 안내에만 쓴다.
 * - 방 안 문과 문 사이에 폭 60cm 길이 있는지, 80cm보다 좁은 곳을 지나는지
 * - 정면에서 쓰는 가구 앞에 문에서 닿는 설 자리가 있는지
 * - 콘센트를 넣었다면 전기가 필요한 가구가 전원선 길이 안에 있는지
 */
export function findLivingIssues({
  rooms,
  furniture,
}: Pick<Page, 'rooms' | 'furniture'>): LivingReport {
  const report: LivingReport = {
    furniture: new Map(),
    rooms: new Map(),
    paths: [],
    checksPower: rooms.some((room) => room.outlets?.length),
  }
  const rects = new Map(furniture.map((item) => [item.id, footprint(item)]))

  for (const room of rooms) {
    const bounds = roomRect(room)
    const inside = furniture.filter((item) => inRoom(room, item))
    const obstacles = furniture
      .filter((item) => item.height > FLAT_HEIGHT)
      .map((item) => rects.get(item.id)!)
      .filter(
        (rect) =>
          rect.left < bounds.right &&
          bounds.left < rect.right &&
          rect.top < bounds.bottom &&
          bounds.top < rect.bottom,
      )

    if (report.checksPower) checkPower(report, room, inside, rects)

    const doorways = doorwaysOf(room, rooms)
    if (!doorways.length) continue
    const grid = buildGrid(room, obstacles, doorways)
    const entrances = doorways.map((door) => entranceCells(grid, door))

    // 첫 문에서 다른 문으로 가는 길. 문이 여럿이면 첫 문을 기준으로 모두 잇는다.
    const pass = spread(grid, entrances[0]!, PASS_WIDTH)
    const comfort = spread(grid, entrances[0]!, COMFORT_WIDTH)
    for (let i = 1; i < doorways.length; i++) {
      const from = doorways[0]!.name
      const to = doorways[i]!.name
      const comfortable = entrances[i]!.find((cell) => comfort[cell] !== -2)
      const passable = entrances[i]!.find((cell) => pass[cell] !== -2)
      if (comfortable !== undefined) {
        report.paths.push({ roomId: room.id, ...toPath(grid, trace(comfort, comfortable)) })
      } else if (passable !== undefined) {
        report.paths.push({ roomId: room.id, ...toPath(grid, trace(pass, passable)) })
        push(report.rooms, room.id, {
          type: 'narrow',
          message: `${from}에서 ${to}으로 가는 길이 ${COMFORT_WIDTH / 10}cm보다 좁아요`,
        })
      } else {
        push(report.rooms, room.id, {
          type: 'blocked',
          message: `${from}에서 ${to}으로 지나갈 길이 없어요`,
        })
      }
    }

    // 정면에서 쓰는 가구는 어느 문에서든 닿으면 된다.
    const reached = spread(grid, entrances.flat(), PASS_WIDTH)
    for (const item of inside) {
      if (!USED_FROM_FRONT.has(item.kind) && !USED_FROM_ANY_SIDE.has(item.kind)) continue
      const areas = standingArea(item, rects.get(item.id)!)
      // 설 자리 안의 칸만 본다.
      const reachable = areas.some((area) => {
        if (area.right < room.x || area.left > room.x + room.width) return false
        if (area.bottom < room.z || area.top > room.z + room.depth) return false
        const [first, last, top, bottom] = cellRange(room, grid.columns, grid.rows, area)
        for (let row = top; row <= bottom; row++) {
          for (let column = first; column <= last; column++) {
            const index = row * grid.columns + column
            if (reached[index] !== -2 && insideRect(grid.center(index), area)) return true
          }
        }
        return false
      })
      if (!reachable) {
        push(report.furniture, item.id, {
          type: 'access',
          message: USED_FROM_ANY_SIDE.has(item.kind)
            ? '문에서 다가갈 자리가 없어요'
            : '앞에 설 자리가 없어요',
        })
      }
    }
  }
  return report
}

function checkPower(
  report: LivingReport,
  room: Room,
  inside: readonly Furniture[],
  rects: ReadonlyMap<string, Rect>,
) {
  const points = (room.outlets ?? []).map((outlet) => outletPoint(room, outlet))
  for (const item of inside) {
    if (!POWERED.has(item.kind)) continue
    if (!points.length) {
      push(report.furniture, item.id, { type: 'power', message: `${room.name}에 콘센트가 없어요` })
      continue
    }
    const rect = rects.get(item.id)!
    const nearest = Math.min(...points.map((point) => distanceToRect(point, rect)))
    if (nearest > CORD_LENGTH) {
      push(report.furniture, item.id, {
        type: 'power',
        message: `가까운 콘센트까지 ${meters(nearest)}라 멀티탭이 필요해요`,
      })
    }
  }
}
