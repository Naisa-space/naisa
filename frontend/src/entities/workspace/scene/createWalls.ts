import { BoxGeometry, Group, Mesh, MeshStandardMaterial, type Object3D, Vector3 } from 'three'

import { doorTypeOf, isOpenBetween, openSpans, WALL_THICKNESS } from '../lib/geometry'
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
export const OPENING_TOP = 2050
export const WINDOW_BOTTOM = 700
const FRAME = 55
/** 콘센트 판 가로·세로·두께와 높이(mm) */
const OUTLET_SIZE: [number, number, number] = [80, 120, 12]
const OUTLET_HEIGHT = 300

const OPPOSITE: Record<WallSide, WallSide> = {
  north: 'south',
  south: 'north',
  east: 'west',
  west: 'east',
}

/** empty면 문·창 없이 자리만 비우고, open이면 바닥부터 천장까지 벽을 세우지 않는다(이어진 옆방과의 경계). */
type WallGap = Opening & { empty?: boolean; open?: boolean }

/**
 * 눌러서 여닫는 문짝·창짝. 여닫이 문은 경첩을 축으로 돌고(rotation.y), 창과 미닫이 문은 옆으로 미끄러진다(position.x).
 * 값은 three 단위(라디안, m)다. 장면을 다시 만들면 모두 닫힌다.
 * follower가 있으면 같이 돈다(접이문의 두 번째 짝은 첫 짝의 factor배로 반대로 접힌다).
 */
export interface OpeningMotion {
  target: Object3D
  property: 'rotation' | 'position'
  closed: number
  opened: number
  open: boolean
  follower?: { target: Object3D; factor: number }
}

/** 문을 끝까지 90도 열면 벽 면에 붙어 깜빡이므로 조금 덜 연다. */
const DOOR_OPEN_ANGLE = (Math.PI / 2) * 0.92
const DOOR_LEAF_DEPTH = 45
const SASH_DEPTH = 30

/** 이 벽과 맞닿은 옆방 */
function neighborsOf(room: Room, side: WallSide, rooms: readonly Room[]) {
  const near = (distance: number) => Math.abs(distance) <= WALL_THICKNESS * 2
  return rooms.filter((other) => {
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

/** 방 사이 벽은 양쪽 방이 하나씩 그리므로, 옆방의 문·창 자리도 비워야 막히지 않는다. */
function neighborGaps(room: Room, side: WallSide, neighbors: readonly Room[]): WallGap[] {
  const horizontal = side === 'north' || side === 'south'
  const length = horizontal ? room.width : room.depth
  return neighbors
    .filter((other) => !isOpenBetween(room, other))
    .flatMap((other) =>
      other.openings
        .filter(({ wall }) => wall === OPPOSITE[side])
        .flatMap((opening): WallGap[] => {
          const from = opening.offset + (horizontal ? other.x - room.x : other.z - room.z)
          const offset = Math.max(0, from)
          const width = Math.min(length, from + opening.width) - offset
          return width > 0 ? [{ ...opening, wall: side, offset, width, empty: true }] : []
        }),
    )
}

function createWall(
  room: Room,
  side: WallSide,
  neighbors: readonly Room[],
  wallColor: string,
  openings: readonly [number, number][] = [],
): Group {
  const shared = neighbors.length > 0
  const wall = new Group()
  const { normal, rotation } = SIDE[side]
  const length = side === 'north' || side === 'south' ? room.width : room.depth
  const height = shared ? Math.min(SHARED_WALL_HEIGHT, room.height) : room.height

  const add = (
    size: [number, number, number],
    x: number,
    bottom: number,
    color: string,
    parent: Object3D = wall,
    z = 0,
  ) => {
    if (size[0] <= 0 || size[1] <= 0) return
    const mesh = new Mesh(
      new BoxGeometry(toWorld(size[0]), toWorld(size[1]), toWorld(size[2])),
      new MeshStandardMaterial({ color, roughness: 0.95 }),
    )
    mesh.position.set(toWorld(x), toWorld(bottom + size[1] / 2), toWorld(z))
    // 벽지를 바꿀 때 장면을 다시 만들지 않고 이 면의 색만 바꾼다.
    if (color === wallColor) mesh.userData.wallpaper = true
    // 숨긴 벽의 그림자가 방 안을 어둡게 만들지 않도록 벽은 그림자를 받기만 한다.
    mesh.receiveShadow = true
    parent.add(mesh)
  }
  const motions: OpeningMotion[] = []
  /** 움직이는 부분. 누르면 이 묶음을 찾아 여닫는다. */
  const movable = (x: number, z: number, motion: Omit<OpeningMotion, 'target' | 'open'>) => {
    const group = new Group()
    group.position.set(toWorld(x), 0, toWorld(z))
    group.userData.motion = { ...motion, target: group, open: false } satisfies OpeningMotion
    motions.push(group.userData.motion)
    wall.add(group)
    return group
  }
  const fill = (from: number, to: number) =>
    add([to - from, height, WALL_THICKNESS], (from + to) / 2, 0, wallColor)

  /**
   * 문 종류별 문짝. 로컬 +z가 방 안쪽이고, south·west는 로컬 x가 offset과 반대로 간다.
   * 여닫이·양여닫이·접이문은 경첩을 축으로 돌고, 미닫이는 벽 면을 따라 경첩 쪽으로 밀린다.
   */
  const addDoor = (opening: Opening, left: number, top: number) => {
    const { width } = opening
    const type = doorTypeOf(opening)
    if (type === 'open') return
    const hingeLeft = (opening.hinge !== 'end') !== mirrored
    const sign = hingeLeft ? 1 : -1
    const inward = opening.swing !== 'out'
    const knob = Math.min(950, top - 160)
    if (type === 'sliding') {
      // 문짝은 열리는 쪽 벽 면에 붙어 있고, 열면 경첩 쪽 벽 앞으로 밀린다.
      const leaf = width
      const z = (inward ? 1 : -1) * (WALL_THICKNESS / 2 + DOOR_LEAF_DEPTH / 2 + 5)
      const center = left + width / 2
      const door = movable(center, z, {
        property: 'position',
        closed: toWorld(center),
        opened: toWorld(center - sign * (leaf - 80)),
      })
      add([leaf, top - 10, DOOR_LEAF_DEPTH], 0, 0, MATERIAL.wood, door)
      // 손잡이는 밀리는 쪽 반대 끝의 오목한 손잡이
      add(
        [30, 200, DOOR_LEAF_DEPTH + 10],
        -sign * (leaf / 2 - 60),
        knob - 40,
        MATERIAL.woodDark,
        door,
      )
      return
    }
    // 경첩이 왼쪽이면 음의 회전이 문짝 끝을 +z(방 안)로 보낸다.
    const turn = (hingeOnLeft: boolean) => -(hingeOnLeft ? 1 : -1) * (inward ? 1 : -1)
    if (type === 'double') {
      const leaf = (width - 40) / 2
      for (const onLeft of [true, false]) {
        const s = onLeft ? 1 : -1
        const door = movable(onLeft ? left + 20 : left + width - 20, 0, {
          property: 'rotation',
          closed: 0,
          opened: turn(onLeft) * DOOR_OPEN_ANGLE,
        })
        add([leaf, top - 20, DOOR_LEAF_DEPTH], (s * leaf) / 2, 0, MATERIAL.wood, door)
        add([30, 120, 80], s * (leaf - 50), knob, MATERIAL.woodDark, door)
      }
      return
    }
    if (type === 'folding') {
      // 두 짝이 경첩 쪽으로 접힌다. 두 번째 짝은 첫 짝 끝을 축으로 두 배만큼 반대로 돈다.
      const panel = (width - 40) / 2
      const angle = turn(hingeLeft) * (Math.PI / 2) * 0.85
      const first = movable(hingeLeft ? left + 20 : left + width - 20, 0, {
        property: 'rotation',
        closed: 0,
        opened: angle,
      })
      add([panel, top - 20, DOOR_LEAF_DEPTH], (sign * panel) / 2, 0, MATERIAL.wood, first)
      const second = new Group()
      second.position.set(toWorld(sign * panel), 0, 0)
      first.add(second)
      add([panel, top - 20, DOOR_LEAF_DEPTH], (sign * panel) / 2, 0, MATERIAL.wood, second)
      add([30, 120, 80], sign * (panel - 50), knob, MATERIAL.woodDark, second)
      ;(first.userData.motion as OpeningMotion).follower = { target: second, factor: -2 }
      return
    }
    const leaf = width - 40
    const door = movable(hingeLeft ? left + 20 : left + width - 20, 0, {
      property: 'rotation',
      closed: 0,
      opened: turn(hingeLeft) * DOOR_OPEN_ANGLE,
    })
    add([leaf, top - 20, DOOR_LEAF_DEPTH], (sign * leaf) / 2, 0, MATERIAL.wood, door)
    // 손잡이는 문짝 양면, 경첩 반대쪽 끝에 단다. 낮은 방 사이 벽에서도 보이게 높이를 맞춘다.
    add([30, 120, 80], sign * (leaf - 70), knob, MATERIAL.woodDark, door)
  }

  // south·west는 로컬 x축이 도면 방향과 반대다.
  const mirrored = side === 'south' || side === 'west'
  const start = ({ offset, width }: Opening) =>
    (mirrored ? length - offset - width : offset) - length / 2
  const apart = (a: { offset: number; width: number }, b: { offset: number; width: number }) =>
    a.offset >= b.offset + b.width || b.offset >= a.offset + a.width
  // 이어진 옆방과의 경계. 겹치는 구간은 하나로 합친다.
  const open: WallGap[] = []
  for (const [from, to] of [...openings].sort((a, b) => a[0] - b[0])) {
    const last = open.at(-1)
    if (last && from <= last.offset + last.width)
      last.width = Math.max(last.width, to - last.offset)
    else open.push({ type: 'door', wall: side, offset: from, width: to - from, open: true })
  }
  const own: WallGap[] = room.openings.filter(
    (opening) => opening.wall === side && open.every((gap) => apart(gap, opening)),
  )
  const gaps = neighborGaps(room, side, neighbors).filter((gap) =>
    [...own, ...open].every((other) => apart(gap, other)),
  )
  const sorted = [...own, ...gaps, ...open].sort((a, b) => start(a) - start(b))

  let cursor = -length / 2 - WALL_THICKNESS
  for (const opening of sorted) {
    const { type, width } = opening
    const left = start(opening)
    const center = left + width / 2
    if (opening.open) {
      // 이어진 공간: 벽도 문틀 위 벽도 없다.
      fill(cursor, left)
      cursor = left + width
      continue
    }
    const top = Math.min(OPENING_TOP, height)
    const bottom = type === 'door' ? 0 : Math.min(WINDOW_BOTTOM, height)
    fill(cursor, left)
    add([width, bottom, WALL_THICKNESS], center, 0, wallColor)
    add([width, height - top, WALL_THICKNESS], center, top, wallColor)
    if (opening.empty) {
      // 문·창은 주인인 방의 벽이 그린다.
    } else if (type === 'door') {
      addDoor(opening, left, top)
    } else if (top > bottom) {
      // 미닫이창: 바깥 틀은 그대로, 두 창짝이 앞뒤로 겹쳐 있고 왼쪽 창짝이 오른쪽으로 밀린다.
      add([width, FRAME, 90], center, bottom, MATERIAL.wood)
      add([width, FRAME, 90], center, top - FRAME, MATERIAL.wood)
      add([FRAME, top - bottom, 90], left + FRAME / 2, bottom, MATERIAL.wood)
      add([FRAME, top - bottom, 90], left + width - FRAME / 2, bottom, MATERIAL.wood)
      const inner = width - FRAME * 2
      const sash = inner / 2 + FRAME / 2
      const glassHeight = top - bottom - FRAME * 2
      const startX = left + FRAME + sash / 2
      const sashes = [
        { x: startX, z: SASH_DEPTH / 2 + 2 },
        { x: left + width - FRAME - sash / 2, z: -SASH_DEPTH / 2 - 2 },
      ]
      sashes.forEach(({ x, z }, index) => {
        const group =
          index === 0
            ? movable(x, z, {
                property: 'position',
                closed: toWorld(x),
                opened: toWorld(x + inner - sash),
              })
            : (() => {
                const fixed = new Group()
                fixed.position.set(toWorld(x), 0, toWorld(z))
                wall.add(fixed)
                return fixed
              })()
        add([sash, glassHeight, 8], 0, bottom + FRAME, MATERIAL.glass, group)
        add(
          [FRAME * 0.7, glassHeight, SASH_DEPTH],
          -sash / 2 + FRAME * 0.35,
          bottom + FRAME,
          MATERIAL.wood,
          group,
        )
        add(
          [FRAME * 0.7, glassHeight, SASH_DEPTH],
          sash / 2 - FRAME * 0.35,
          bottom + FRAME,
          MATERIAL.wood,
          group,
        )
      })
    }
    cursor = left + width
  }
  fill(cursor, length / 2 + WALL_THICKNESS)

  // 콘센트: 바닥에서 300mm, 벽 안쪽 면에 붙은 작은 판
  for (const outlet of room.outlets ?? []) {
    if (outlet.wall !== side) continue
    const { offset } = outlet
    const along = (mirrored ? length - offset : offset) - length / 2
    const plate = new Mesh(
      new BoxGeometry(toWorld(OUTLET_SIZE[0]), toWorld(OUTLET_SIZE[1]), toWorld(OUTLET_SIZE[2])),
      new MeshStandardMaterial({ color: MATERIAL.outlet, roughness: 0.6 }),
    )
    plate.position.set(
      toWorld(along),
      toWorld(OUTLET_HEIGHT),
      toWorld(WALL_THICKNESS / 2 + OUTLET_SIZE[2] / 2),
    )
    plate.userData.outlet = true
    wall.add(plate)
  }

  wall.position.set(
    toWorld(room.x + room.width / 2 + normal.x * ((room.width + WALL_THICKNESS) / 2)),
    0,
    toWorld(room.z + room.depth / 2 + normal.z * ((room.depth + WALL_THICKNESS) / 2)),
  )
  wall.rotation.y = rotation
  wall.userData.normal = normal
  wall.userData.motions = motions
  return wall
}

export const createWalls = (rooms: readonly Room[], wallColor: string): Group[] =>
  rooms.flatMap((room) =>
    (Object.keys(SIDE) as WallSide[]).map((side) =>
      createWall(
        room,
        side,
        neighborsOf(room, side, rooms),
        wallColor,
        openSpans(room, side, rooms),
      ),
    ),
  )
