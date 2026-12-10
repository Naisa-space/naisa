import { BoxGeometry, Group, Mesh, MeshStandardMaterial, Vector3 } from 'three'

import { WALL_THICKNESS } from '../lib/geometry'
import type { Opening, Room, WallSide } from '../model/types'
import { toWorld } from './createFurnitureModel'
import { MATERIAL } from './palette'

/** 바깥쪽 법선과, 로컬 +z가 방 안쪽을 보게 하는 회전 */
const SIDE: Record<WallSide, { normal: Vector3; rotation: number }> = {
  north: { normal: new Vector3(0, 0, -1), rotation: 0 },
  south: { normal: new Vector3(0, 0, 1), rotation: Math.PI },
  west: { normal: new Vector3(-1, 0, 0), rotation: Math.PI / 2 },
  east: { normal: new Vector3(1, 0, 0), rotation: -Math.PI / 2 },
}
/** 방과 방 사이 벽은 낮게 잘라 안쪽이 보이게 한다. */
const SHARED_WALL_HEIGHT = 900
const OPENING_TOP = 2050
const WINDOW_BOTTOM = 700
const FRAME = 55

function isShared(room: Room, side: WallSide, rooms: readonly Room[]) {
  const near = (distance: number) => Math.abs(distance) <= WALL_THICKNESS * 2
  return rooms.some((other) => {
    if (other.id === room.id) return false
    const sameRow = other.z < room.z + room.depth && room.z < other.z + other.depth
    const sameColumn = other.x < room.x + room.width && room.x < other.x + other.width
    switch (side) {
      case 'east':
        return sameRow && near(other.x - room.x - room.width)
      case 'west':
        return sameRow && near(room.x - other.x - other.width)
      case 'south':
        return sameColumn && near(other.z - room.z - room.depth)
      case 'north':
        return sameColumn && near(room.z - other.z - other.depth)
    }
  })
}

function createWall(room: Room, side: WallSide, shared: boolean): Group {
  const wall = new Group()
  const { normal, rotation } = SIDE[side]
  const length = side === 'north' || side === 'south' ? room.width : room.depth
  const height = shared ? Math.min(SHARED_WALL_HEIGHT, room.height) : room.height

  const add = (size: [number, number, number], x: number, bottom: number, color: string) => {
    if (size[0] <= 0 || size[1] <= 0) return
    const mesh = new Mesh(
      new BoxGeometry(toWorld(size[0]), toWorld(size[1]), toWorld(size[2])),
      new MeshStandardMaterial({ color, roughness: 0.95 }),
    )
    mesh.position.set(toWorld(x), toWorld(bottom + size[1] / 2), 0)
    // 숨긴 벽의 그림자가 방 안을 어둡게 만들지 않도록 벽은 그림자를 받기만 한다.
    mesh.receiveShadow = true
    wall.add(mesh)
  }
  const fill = (from: number, to: number) =>
    add([to - from, height, WALL_THICKNESS], (from + to) / 2, 0, MATERIAL.wall)

  // south·west는 로컬 x축이 도면 방향과 반대다.
  const mirrored = side === 'south' || side === 'west'
  const start = ({ offset, width }: Opening) =>
    (mirrored ? length - offset - width : offset) - length / 2
  const openings = room.openings
    .filter((opening) => opening.wall === side)
    .sort((a, b) => start(a) - start(b))

  let cursor = -length / 2 - WALL_THICKNESS
  for (const opening of openings) {
    const { type, width } = opening
    const left = start(opening)
    const center = left + width / 2
    const top = Math.min(OPENING_TOP, height)
    const bottom = type === 'door' ? 0 : Math.min(WINDOW_BOTTOM, height)
    fill(cursor, left)
    add([width, bottom, WALL_THICKNESS], center, 0, MATERIAL.wall)
    add([width, height - top, WALL_THICKNESS], center, top, MATERIAL.wall)
    if (type === 'door') {
      add([width - 40, top - 20, 45], center, 0, MATERIAL.wood)
      if (!shared) add([30, 120, 80], center + width * 0.38, 950, MATERIAL.woodDark)
    } else if (top > bottom) {
      const panes = Math.max(2, Math.round(width / 700))
      add([width, top - bottom, 12], center, bottom, MATERIAL.glass)
      add([width, FRAME, 90], center, bottom, MATERIAL.wood)
      add([width, FRAME, 90], center, top - FRAME, MATERIAL.wood)
      for (let i = 0; i <= panes; i++) {
        const x = left + FRAME / 2 + ((width - FRAME) / panes) * i
        add([FRAME, top - bottom, 88], x, bottom, MATERIAL.wood)
      }
    }
    cursor = left + width
  }
  fill(cursor, length / 2 + WALL_THICKNESS)

  wall.position.set(
    toWorld(room.x + room.width / 2 + normal.x * ((room.width + WALL_THICKNESS) / 2)),
    0,
    toWorld(room.z + room.depth / 2 + normal.z * ((room.depth + WALL_THICKNESS) / 2)),
  )
  wall.rotation.y = rotation
  wall.userData.normal = normal
  return wall
}

export const createWalls = (rooms: readonly Room[]): Group[] =>
  rooms.flatMap((room) =>
    (Object.keys(SIDE) as WallSide[]).map((side) =>
      createWall(room, side, isShared(room, side, rooms)),
    ),
  )
