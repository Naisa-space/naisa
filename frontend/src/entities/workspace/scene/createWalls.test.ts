import { Box3, Mesh, Vector3 } from 'three'
import { describe, expect, it } from 'vitest'

import type { Opening, Room } from '../model/types'
import { toWorld } from './createFurnitureModel'
import { createWalls, type OpeningMotion } from './createWalls'

const room = (
  id: string,
  x: number,
  z: number,
  width: number,
  depth: number,
  extra: Partial<Room> = {},
): Room => ({
  id,
  name: id,
  x,
  z,
  width,
  depth,
  height: 2300,
  openings: [],
  ...extra,
})

/** 도면 점(mm) 위, 높이 0.5m에 벽 조각(방 사이 벽은 0.9m로 낮다)이 있는지 */
function wallAt(rooms: Room[], x: number, z: number) {
  const point = new Vector3(toWorld(x), 0.5, toWorld(z))
  return createWalls(rooms, '#ffffff').some((wall) => {
    wall.updateMatrixWorld(true)
    let hit = false
    wall.traverse((part) => {
      if (
        part instanceof Mesh &&
        part.userData.wallpaper &&
        new Box3().setFromObject(part).containsPoint(point)
      )
        hit = true
    })
    return hit
  })
}

const motions = (opening: Opening) =>
  createWalls([room('a', 0, 0, 3000, 3000, { openings: [opening] })], '#ffffff').flatMap(
    (wall) => wall.userData.motions as OpeningMotion[],
  )

describe('벽 없이 이어진 방', () => {
  // 거실(0~3000) 오른쪽에 벽 두께만큼 떨어져 더 짧은 복도(z 500~2500)가 붙어 있다.
  const hall = room('hall', 3120, 500, 2000, 2000)

  it('이어지지 않았으면 경계에 벽이 선다', () => {
    expect(wallAt([room('living', 0, 0, 3000, 3000), hall], 3060, 1500)).toBe(true)
  })

  it('이어졌으면 맞닿은 구간에는 벽이 없고, 그 밖은 벽이 남는다', () => {
    const rooms = [room('living', 0, 0, 3000, 3000, { openTo: ['hall'] }), hall]
    expect(wallAt(rooms, 3060, 1500)).toBe(false)
    expect(wallAt(rooms, 3060, 200)).toBe(true)
    expect(wallAt(rooms, 3060, 2800)).toBe(true)
  })

  it('한쪽 방에만 적혀 있어도 이어진 것으로 본다', () => {
    const rooms = [room('living', 0, 0, 3000, 3000), { ...hall, openTo: ['living'] }]
    expect(wallAt(rooms, 3060, 1500)).toBe(false)
  })
})

describe('문 종류', () => {
  const door = (extra: Partial<Opening>): Opening => ({
    type: 'door',
    wall: 'south',
    offset: 500,
    width: 900,
    ...extra,
  })

  it('여닫이는 한 짝이 돈다', () => {
    expect(motions(door({}))).toMatchObject([{ property: 'rotation' }])
  })

  it('양여닫이는 두 짝이 같은 쪽으로 돈다', () => {
    const [left, right] = motions(door({ doorType: 'double' }))
    expect(left?.property).toBe('rotation')
    expect(right?.property).toBe('rotation')
    expect(Math.sign(left!.opened)).toBe(-Math.sign(right!.opened))
  })

  it('미닫이는 돌지 않고 벽을 따라 밀린다', () => {
    const [slide] = motions(door({ doorType: 'sliding' }))
    expect(slide?.property).toBe('position')
    expect(Math.abs(slide!.opened - slide!.closed)).toBeGreaterThan(0.5)
  })

  it('접이문은 두 번째 짝이 반대로 접힌다', () => {
    const [fold] = motions(door({ doorType: 'folding' }))
    expect(fold?.follower?.factor).toBe(-2)
  })

  it('문 없는 출입구는 움직이는 문짝이 없다', () => {
    expect(motions(door({ doorType: 'open' }))).toEqual([])
  })
})
