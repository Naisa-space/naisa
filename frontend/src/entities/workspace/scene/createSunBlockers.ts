import { BoxGeometry, Group, Mesh, MeshBasicMaterial } from 'three'

import { openSpans, WALL_THICKNESS } from '../lib/geometry'
import type { Room, WallSide } from '../model/types'
import { toWorld } from './createFurnitureModel'
import { OPENING_TOP, WINDOW_BOTTOM } from './createWalls'

/** 막이만 두는 층. 화면 카메라는 0번 층만 보므로 그리지 않고, 해의 그림자 카메라만 이 층을 본다. */
export const SUN_BLOCKER_LAYER = 1

/**
 * 햇빛을 막는 보이지 않는 벽과 천장. 화면에는 그리지 않고 그림자만 드리운다.
 * 보이는 벽은 시점 쪽을 숨기고 방 사이 벽을 낮게 잘라, 그것으로는 빛이 숨긴 벽을 지나 방 안을 모두 비춘다.
 * 창 자리와 벽 없이 이어진 옆방과의 경계만 뚫고 문은 닫힌 것으로 본다.
 */
export function createSunBlockers(rooms: readonly Room[]): Group {
  const group = new Group()
  group.name = 'sun-blockers'
  // 색·깊이를 쓰지 않으면 화면에는 보이지 않고, 그림자 지도에는 깊이 재질로 그려진다.
  const material = new MeshBasicMaterial({ colorWrite: false, depthWrite: false })
  const half = WALL_THICKNESS / 2
  // 보이는 벽 안쪽 면과 겹치면 그 면에 그림자 얼룩이 생겨, 벽 두께의 바깥쪽 절반에만 둔다.
  const add = (width: number, height: number, depth: number, x: number, y: number, z: number) => {
    if (width <= 0 || height <= 0 || depth <= 0) return
    const mesh = new Mesh(
      new BoxGeometry(toWorld(width), toWorld(height), toWorld(depth)),
      material,
    )
    mesh.position.set(toWorld(x), toWorld(y), toWorld(z))
    // 층은 부모에게서 물려받지 않아 조각마다 정한다.
    mesh.layers.set(SUN_BLOCKER_LAYER)
    mesh.castShadow = true
    mesh.receiveShadow = false
    group.add(mesh)
  }

  for (const room of rooms) {
    // 천장: 벽 바깥까지 덮는다.
    add(
      room.width + WALL_THICKNESS * 2,
      20,
      room.depth + WALL_THICKNESS * 2,
      room.x + room.width / 2,
      room.height + 10,
      room.z + room.depth / 2,
    )
    for (const side of ['north', 'south', 'east', 'west'] as WallSide[]) {
      const horizontal = side === 'north' || side === 'south'
      const length = horizontal ? room.width : room.depth
      const windows = room.openings
        .filter((opening) => opening.wall === side && opening.type === 'window')
        .map(
          ({ offset, width }) => [Math.max(0, offset), Math.min(length, offset + width)] as const,
        )
        .filter(([from, to]) => to > from)
        .sort((a, b) => a[0] - b[0])
      // 벽을 따라 잰 위치(from~to)의 조각을 벽 바깥쪽 절반에 놓는다. 모서리를 막도록 양 끝을 벽 두께만큼 늘린다.
      const piece = (from: number, to: number, bottom: number, top: number) => {
        const along = (from + to) / 2
        const across = {
          north: room.z - half - half / 2,
          south: room.z + room.depth + half + half / 2,
          west: room.x - half - half / 2,
          east: room.x + room.width + half + half / 2,
        }[side]
        const y = (bottom + top) / 2
        if (horizontal) add(to - from, top - bottom, half, room.x + along, y, across)
        else add(half, top - bottom, to - from, across, y, room.z + along)
      }
      const top = room.height
      const open = openSpans(room, side, rooms)
      const gaps = [
        ...windows
          .filter(([from, to]) => open.every(([a, b]) => to <= a || b <= from))
          .map(([from, to]) => ({ from, to, open: false })),
        ...open.map(([from, to]) => ({ from, to, open: true })),
      ].sort((a, b) => a.from - b.from)
      let cursor = -WALL_THICKNESS
      for (const { from, to, open: through } of gaps) {
        if (from < cursor) {
          cursor = Math.max(cursor, to)
          continue
        }
        piece(cursor, from, 0, top)
        if (!through) {
          piece(from, to, 0, Math.min(WINDOW_BOTTOM, top))
          piece(from, to, Math.min(OPENING_TOP, top), top)
        }
        cursor = to
      }
      piece(cursor, length + WALL_THICKNESS, 0, top)
    }
  }
  return group
}
