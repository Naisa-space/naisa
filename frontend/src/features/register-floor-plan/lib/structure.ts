import { type Opening, type Room, WALL_THICKNESS, type WallSide } from '@/entities/workspace'

/** 이미지 위의 점은 px, 방 위의 점은 mm */
export interface Point {
  x: number
  z: number
}

export interface Line {
  from: Point
  to: Point
}

export const LENGTH_RANGE = { min: 500, max: 50000 }
export const ROOM_RANGE = { min: 500, max: 20000 }
export const HEIGHT_RANGE = { min: 1800, max: 5000 }
export const OPENING_MIN = 300

export const DEFAULT_HEIGHT = 2300
const DEFAULT_WIDTH = { door: 900, window: 1800 }
const GRID = 10
/** 이 거리 안에 다른 방의 벽이 있으면 맞춘다. */
const SNAP = 250
const MIN_LINE = 10

export const round = (value: number) => Math.round(value / GRID) * GRID
const clamp = (value: number, min: number, max: number) => Math.min(Math.max(value, min), max)
const within = (value: number, { min, max }: { min: number; max: number }) =>
  Number.isFinite(value) && value >= min && value <= max

export const lineLength = ({ from, to }: Line) => Math.hypot(to.x - from.x, to.z - from.z)

/** 거의 수평·수직으로 그은 선은 반듯하게 편다. */
export function straighten(from: Point, to: Point): Point {
  const dx = Math.abs(to.x - from.x)
  const dz = Math.abs(to.z - from.z)
  if (dz < dx * 0.06) return { x: to.x, z: from.z }
  if (dx < dz * 0.06) return { x: from.x, z: to.z }
  return to
}

/** 이미지 1px이 나타내는 mm. 선이나 길이가 올바르지 않으면 undefined */
export function mmPerPixel(line: Line | undefined, length: number): number | undefined {
  if (!line || lineLength(line) < MIN_LINE || !within(length, LENGTH_RANGE)) return undefined
  return length / lineLength(line)
}

/** 축척을 다시 맞췄을 때 그려 둔 방이 이미지의 같은 자리에 남게 한다. */
export const rescaleRooms = (rooms: readonly Room[], ratio: number): Room[] =>
  rooms.map((room) => ({
    ...room,
    x: round(room.x * ratio),
    z: round(room.z * ratio),
    width: round(room.width * ratio),
    depth: round(room.depth * ratio),
    openings: room.openings.map((opening) => ({
      ...opening,
      offset: round(opening.offset * ratio),
      width: round(opening.width * ratio),
    })),
  }))

const nearest = (value: number, candidates: number[]) =>
  candidates
    .filter((candidate) => Math.abs(candidate - value) <= SNAP)
    .sort((a, b) => Math.abs(a - value) - Math.abs(b - value))[0] ?? round(value)

/** 두 점을 모서리로 하는 방. 옆방과 벽 하나 간격이 되거나 벽 선이 나란해지게 맞춘다. */
export function createRoom(a: Point, b: Point, rooms: readonly Room[]): Room {
  const start = { x: Math.min(a.x, b.x), z: Math.min(a.z, b.z) }
  const end = { x: Math.max(a.x, b.x), z: Math.max(a.z, b.z) }
  const left = nearest(
    start.x,
    rooms.flatMap((room) => [room.x, room.x + room.width + WALL_THICKNESS]),
  )
  const right = nearest(
    end.x,
    rooms.flatMap((room) => [room.x + room.width, room.x - WALL_THICKNESS]),
  )
  const top = nearest(
    start.z,
    rooms.flatMap((room) => [room.z, room.z + room.depth + WALL_THICKNESS]),
  )
  const bottom = nearest(
    end.z,
    rooms.flatMap((room) => [room.z + room.depth, room.z - WALL_THICKNESS]),
  )
  let number = rooms.length + 1
  while (rooms.some(({ name }) => name === `방 ${number}`)) number++
  return {
    id: crypto.randomUUID(),
    name: `방 ${number}`,
    x: left,
    z: top,
    width: right - left,
    depth: bottom - top,
    height: DEFAULT_HEIGHT,
    openings: [],
  }
}

/** 크기를 유지한 채 옮기고, 옆방 벽에 가까우면 맞춘다. */
export function moveRoom(room: Room, to: Point, rooms: readonly Room[]): Room {
  const others = rooms.filter(({ id }) => id !== room.id)
  return {
    ...room,
    x: nearest(
      to.x,
      others.flatMap((other) => [
        other.x,
        other.x + other.width + WALL_THICKNESS,
        other.x + other.width - room.width,
        other.x - WALL_THICKNESS - room.width,
      ]),
    ),
    z: nearest(
      to.z,
      others.flatMap((other) => [
        other.z,
        other.z + other.depth + WALL_THICKNESS,
        other.z + other.depth - room.depth,
        other.z - WALL_THICKNESS - room.depth,
      ]),
    ),
  }
}

export const wallLength = (room: Room, wall: WallSide) =>
  wall === 'north' || wall === 'south' ? room.width : room.depth

/** 치수를 바꾼 방. 문·창은 새 벽 길이 안으로 옮긴다. */
export function resizeRoom(room: Room, size: Partial<Pick<Room, 'width' | 'depth'>>): Room {
  const next = { ...room, ...size }
  return {
    ...next,
    openings: room.openings.map((opening) => {
      const length = wallLength(next, opening.wall)
      if (!within(length, ROOM_RANGE)) return opening
      const width = Math.min(opening.width, length)
      return { ...opening, width, offset: clamp(opening.offset, 0, length - width) }
    }),
  }
}

export interface WallPoint {
  roomId: string
  wall: WallSide
  /** 벽의 왼쪽(세로 벽은 위쪽) 끝에서 떨어진 거리 */
  offset: number
}

/** 점에서 가장 가까운 벽. tolerance보다 멀면 undefined */
export function findWall(
  point: Point,
  rooms: readonly Room[],
  tolerance: number,
): WallPoint | undefined {
  let found: (WallPoint & { distance: number }) | undefined
  for (const room of rooms) {
    const x = point.x - room.x
    const z = point.z - room.z
    const walls: [WallSide, number, number][] = [
      ['north', Math.abs(z), x],
      ['south', Math.abs(z - room.depth), x],
      ['west', Math.abs(x), z],
      ['east', Math.abs(x - room.width), z],
    ]
    for (const [wall, distance, offset] of walls) {
      if (distance > tolerance || offset < 0 || offset > wallLength(room, wall)) continue
      if (!found || distance < found.distance) found = { roomId: room.id, wall, offset, distance }
    }
  }
  return found && { roomId: found.roomId, wall: found.wall, offset: found.offset }
}

/** 벽을 누르면 기본 폭, 벽을 따라 끌면 끈 만큼의 문·창을 만든다. */
export function createOpening(
  type: Opening['type'],
  room: Room,
  { wall, offset }: WallPoint,
  end?: Point,
): Opening {
  const length = wallLength(room, wall)
  if (end) {
    const other = wall === 'north' || wall === 'south' ? end.x - room.x : end.z - room.z
    const from = round(clamp(Math.min(offset, other), 0, length))
    const to = round(clamp(Math.max(offset, other), 0, length))
    if (to - from >= OPENING_MIN) return { type, wall, offset: from, width: to - from }
  }
  const width = Math.min(DEFAULT_WIDTH[type], length)
  return { type, wall, width, offset: round(clamp(offset - width / 2, 0, length - width)) }
}

const openingsOverlap = (openings: readonly Opening[]) =>
  openings.some((a, index) =>
    openings
      .slice(index + 1)
      .some(
        (b) => a.wall === b.wall && a.offset < b.offset + b.width && b.offset < a.offset + a.width,
      ),
  )

/** 벽 하나 간격도 남지 않으면 겹친 것으로 본다. */
const roomsOverlap = (a: Room, b: Room) =>
  a.x < b.x + b.width + WALL_THICKNESS &&
  b.x < a.x + a.width + WALL_THICKNESS &&
  a.z < b.z + b.depth + WALL_THICKNESS &&
  b.z < a.z + a.depth + WALL_THICKNESS

const rangeText = ({ min, max }: { min: number; max: number }) =>
  `${min.toLocaleString('ko-KR')}~${max.toLocaleString('ko-KR')}mm`

/** 방 ID별 고칠 점. 비어 있어야 3D 공간을 만들 수 있다. */
export function findStructureErrors(rooms: readonly Room[]): Map<string, string[]> {
  const errors = new Map<string, string[]>()
  for (const room of rooms) {
    const found: string[] = []
    if (!room.name.trim()) found.push('방 이름을 입력해 주세요')
    if (!within(room.width, ROOM_RANGE) || !within(room.depth, ROOM_RANGE))
      found.push(`가로와 깊이는 ${rangeText(ROOM_RANGE)}로 입력해 주세요`)
    if (!within(room.height, HEIGHT_RANGE))
      found.push(`높이는 ${rangeText(HEIGHT_RANGE)}로 입력해 주세요`)
    for (const other of rooms)
      if (other.id !== room.id && roomsOverlap(room, other))
        found.push(`${other.name}과(와) 겹치거나 벽 두께(${WALL_THICKNESS}mm)보다 가까워요`)
    if (
      room.openings.some(
        ({ wall, offset, width }) =>
          !(width >= OPENING_MIN) || offset < 0 || offset + width > wallLength(room, wall),
      )
    )
      found.push(`문·창 폭은 ${OPENING_MIN}mm 이상, 벽 길이 이하로 입력해 주세요`)
    if (openingsOverlap(room.openings)) found.push('문이나 창이 서로 겹쳐요')
    if (found.length) errors.set(room.id, found)
  }
  return errors
}

/** 두 방을 벽 없이 잇거나(open) 다시 벽으로 막는다. 막을 때는 양쪽에 남은 기록을 모두 지운다. */
export function setOpenBetween(
  rooms: readonly Room[],
  roomId: string,
  otherId: string,
  open: boolean,
): Room[] {
  return rooms.map((room) => {
    if (room.id !== roomId && room.id !== otherId) return room
    const target = room.id === roomId ? otherId : roomId
    const rest = (room.openTo ?? []).filter((id) => id !== target)
    const next = open && room.id === roomId ? [...rest, target] : rest
    const base: Room = { ...room, openTo: next }
    if (!next.length) delete base.openTo
    return base
  })
}

/** 방을 지우고, 다른 방에 남은 그 방과의 연결도 지운다. */
export function removeRoomFrom(rooms: readonly Room[], roomId: string): Room[] {
  return rooms
    .filter(({ id }) => id !== roomId)
    .map((room) => {
      if (!room.openTo?.includes(roomId)) return room
      const { openTo, ...base } = room
      const rest = openTo.filter((id) => id !== roomId)
      return rest.length ? { ...base, openTo: rest } : base
    })
}
