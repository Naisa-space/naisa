import { describe, expect, it } from 'vitest'

import type { Room } from '@/entities/workspace'

import { imageFileError, MAX_IMAGE_SIZE } from './imageFile'
import {
  createOpening,
  createRoom,
  findStructureErrors,
  findWall,
  mmPerPixel,
  moveRoom,
  rescaleRooms,
  resizeRoom,
  straighten,
} from './structure'

const room = (override: Partial<Room> = {}): Room => ({
  id: 'a',
  name: '거실',
  x: 1000,
  z: 1000,
  width: 4000,
  depth: 3000,
  height: 2300,
  openings: [],
  ...override,
})

describe('평면도 파일', () => {
  it('JPG·PNG 10MB까지만 받는다', () => {
    expect(imageFileError({ type: 'image/png', size: MAX_IMAGE_SIZE })).toBeUndefined()
    expect(imageFileError({ type: 'image/png', size: MAX_IMAGE_SIZE + 1 })).toContain('10MB')
    expect(imageFileError({ type: 'application/pdf', size: 1 })).toContain('PDF')
    expect(imageFileError({ type: 'image/gif', size: 1 })).toContain('JPG나 PNG')
  })
})

describe('축척', () => {
  const line = { from: { x: 0, z: 0 }, to: { x: 300, z: 400 } }

  it('선 길이와 실제 길이로 1px의 mm를 구한다', () => {
    expect(mmPerPixel(line, 5000)).toBe(10)
  })

  it('점이 같거나 길이가 0 이하면 구하지 않는다', () => {
    expect(mmPerPixel({ from: line.from, to: line.from }, 5000)).toBeUndefined()
    expect(mmPerPixel(line, 0)).toBeUndefined()
    expect(mmPerPixel(line, -100)).toBeUndefined()
    expect(mmPerPixel(undefined, 5000)).toBeUndefined()
  })

  it('거의 수평인 선은 펴고 비스듬한 선은 그대로 둔다', () => {
    expect(straighten({ x: 0, z: 0 }, { x: 200, z: 5 })).toEqual({ x: 200, z: 0 })
    expect(straighten({ x: 0, z: 0 }, { x: 200, z: 100 })).toEqual({ x: 200, z: 100 })
  })

  it('축척을 바꾸면 방과 문도 같은 비율로 바뀐다', () => {
    const door = { type: 'door', wall: 'south', offset: 100, width: 900 } as const
    expect(rescaleRooms([room({ openings: [door] })], 2)[0]).toMatchObject({
      x: 2000,
      width: 8000,
      openings: [{ offset: 200, width: 1800 }],
    })
  })
})

describe('방', () => {
  it('어느 방향으로 끌어도 같은 방이 되고 옆방과 벽 하나 간격을 둔다', () => {
    const next = createRoom({ x: 8000, z: 3950 }, { x: 5060, z: 1040 }, [room()])
    expect(next).toMatchObject({ x: 5120, z: 1000, width: 2880, depth: 3000 })
    expect(findStructureErrors([room(), next]).size).toBe(0)
  })

  it('옮길 때도 옆방 벽에 맞춘다', () => {
    const other = room({ id: 'b', width: 2000 })
    expect(moveRoom(other, { x: 5200, z: 1100 }, [room(), other])).toMatchObject({
      x: 5120,
      z: 1000,
    })
  })

  it('작아진 벽에 맞게 문을 옮긴다', () => {
    const door = { type: 'door', wall: 'south', offset: 3000, width: 900 } as const
    expect(resizeRoom(room({ openings: [door] }), { width: 2000 }).openings).toEqual([
      { ...door, offset: 1100 },
    ])
  })

  it('겹친 방과 잘못된 치수를 알린다', () => {
    const overlapped = findStructureErrors([room(), room({ id: 'b', name: '침실', x: 4900 })])
    expect([...overlapped.keys()]).toEqual(['a', 'b'])
    expect(findStructureErrors([room({ width: 0 })]).get('a')).toHaveLength(1)
    expect(findStructureErrors([room({ height: -1 })]).get('a')).toHaveLength(1)
    expect(findStructureErrors([room({ name: ' ' })]).get('a')).toHaveLength(1)
  })
})

describe('문·창', () => {
  it('가까운 벽을 찾아 누르면 기본 폭, 끌면 끈 만큼 만든다', () => {
    const wall = findWall({ x: 2000, z: 4050 }, [room()], 300)!
    expect(wall).toEqual({ roomId: 'a', wall: 'south', offset: 1000 })
    expect(createOpening('door', room(), wall)).toEqual({
      type: 'door',
      wall: 'south',
      offset: 550,
      width: 900,
    })
    expect(createOpening('window', room(), wall, { x: 3200, z: 4000 })).toMatchObject({
      offset: 1000,
      width: 1200,
    })
  })

  it('벽에서 멀면 만들지 않는다', () => {
    expect(findWall({ x: 3000, z: 2500 }, [room()], 300)).toBeUndefined()
  })

  it('서로 겹치거나 벽을 벗어나면 알린다', () => {
    const door = { type: 'door', wall: 'south', offset: 0, width: 900 } as const
    const window = { type: 'window', wall: 'south', offset: 800, width: 900 } as const
    expect(findStructureErrors([room({ openings: [door, window] })]).get('a')).toHaveLength(1)
    expect(
      findStructureErrors([room({ openings: [{ ...door, offset: 3500 }] })]).get('a'),
    ).toHaveLength(1)
  })
})
