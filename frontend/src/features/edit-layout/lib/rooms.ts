import {
  findRoomAt,
  type Furniture,
  type Opening,
  type Room,
  WALL_THICKNESS,
  type WallSide,
} from '@/entities/workspace'

export interface RoomInput {
  name: string
  width: number
  depth: number
  height: number
  door: WallSide | ''
  window: WallSide | ''
}

const wallLength = (wall: WallSide, size: { width: number; depth: number }) =>
  wall === 'north' || wall === 'south' ? size.width : size.depth

function createOpening(type: Opening['type'], wall: WallSide, input: RoomInput): Opening {
  const length = wallLength(wall, input)
  if (type === 'door') return { type, wall, offset: 100, width: Math.min(900, length - 200) }
  const width = Math.min(1800, length - 400)
  return { type, wall, offset: Math.round((length - width) / 2), width }
}

/** 입력값으로 방을 만든다. 벽 위치와 길이가 그대로면 기존 문·창 위치를 유지한다. */
export function toRoom(input: RoomInput, previous?: Room): Room {
  const openings = (['door', 'window'] as const).flatMap((type) => {
    const wall = input[type]
    if (!wall) return []
    const kept = previous?.openings.find(
      (opening) => opening.type === type && opening.wall === wall,
    )
    const sameLength = previous && wallLength(wall, previous) === wallLength(wall, input)
    return [kept && sameLength ? kept : createOpening(type, wall, input)]
  })
  const { name, width, depth, height } = input
  // 콘센트는 따로 고친다. 벽이 짧아졌으면 벽 끝에 맞춘다.
  const outlets = previous?.outlets?.map((outlet) => ({
    ...outlet,
    offset: Math.min(outlet.offset, wallLength(outlet.wall, input)),
  }))
  return {
    id: previous?.id ?? crypto.randomUUID(),
    name: name.trim(),
    ...(previous?.type ? { type: previous.type } : {}),
    width,
    depth,
    height,
    x: previous?.x ?? Number.POSITIVE_INFINITY,
    z: 0,
    openings,
    ...(outlets?.length ? { outlets } : {}),
  }
}

/** 방이 옮겨진 만큼 안에 있던 가구도 옮기고, 없어진 방의 가구는 뺀다. */
export function followRooms(
  previous: readonly Room[],
  next: readonly Room[],
  furniture: Furniture[],
): Furniture[] {
  return furniture.flatMap((item) => {
    const from = findRoomAt(item, previous)
    if (!from) return [item]
    const to = next.find(({ id }) => id === from.id)
    if (!to) return []
    if (to.x === from.x && to.z === from.z) return [item]
    return [{ ...item, x: item.x + to.x - from.x, z: item.z + to.z - from.z }]
  })
}

/** 방을 왼쪽부터 벽 하나 간격으로 이어 붙이고, 안에 있던 가구도 같이 옮긴다. */
export function arrangeRooms(
  previous: readonly Room[],
  next: readonly Room[],
  furniture: Furniture[],
) {
  let x = 0
  const rooms = next.map((room) => {
    const arranged = { ...room, x }
    x += room.width + WALL_THICKNESS
    return arranged
  })
  return { rooms, furniture: followRooms(previous, rooms, furniture) }
}
