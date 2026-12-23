import { describe, expect, it } from 'vitest'

import { WALL_THICKNESS } from '@/entities/workspace'

import type { ScannedLayout } from '../api/floorPlanScanApi'
import { scaleLineOf, scaleOf, toRooms } from './recognizedLayout'
import { findStructureErrors, removeRoomFrom, setOpenBetween } from './structure'

/** 1000 × 500px 이미지. 기준선 100px = 1000mm라 1px = 10mm다. */
const image = { width: 1000, height: 500 }
const layout = (rooms: ScannedLayout['rooms']): ScannedLayout => ({
  plan: true,
  scale: { x1: 100, y1: 500, x2: 200, y2: 500, mm: 1000 },
  rooms,
})

describe('scaleLineOf', () => {
  it('0~1000 좌표를 이미지 px로 바꾸고 실제 길이를 함께 준다', () => {
    const { line, length } = scaleLineOf(layout([]), image)
    expect(line).toEqual({ from: { x: 100, z: 250 }, to: { x: 200, z: 250 } })
    expect(length).toBe(1000)
    expect(scaleOf(layout([]), image)).toBe(10)
  })

  it('길이가 없는 선은 축척을 만들지 않는다', () => {
    const flat = { ...layout([]), scale: { x1: 5, y1: 5, x2: 5, y2: 5, mm: 900 } }
    expect(scaleOf(flat, image)).toBeUndefined()
  })
})

describe('toRooms', () => {
  it('벽 중심선을 벽 두께 절반씩 줄여 방 안쪽으로 만든다', () => {
    const [room] = toRooms(
      layout([{ name: '거실', x: 100, y: 100, w: 400, h: 600, openings: [] }]),
      image,
      10,
    )
    // x: 100px = 1000mm, 너비 400px = 4000mm, y: 50px = 500mm, 높이 300px = 3000mm
    expect(room).toMatchObject({
      name: '거실',
      x: 1000 + WALL_THICKNESS / 2,
      z: 500 + WALL_THICKNESS / 2,
      width: 4000 - WALL_THICKNESS,
      depth: 3000 - WALL_THICKNESS,
      height: 2300,
    })
  })

  it('조금씩 어긋난 경계를 맞춰 옆방과 정확히 벽 하나만큼 떨어지게 한다', () => {
    const rooms = toRooms(
      layout([
        { name: '방', x: 100, y: 100, w: 300, h: 400, openings: [] },
        // 왼쪽 경계를 405로 읽었다(앞 방의 오른쪽은 400).
        { name: '방', x: 405, y: 104, w: 300, h: 396, openings: [] },
      ]),
      image,
      10,
    )
    expect(rooms[1]!.x - (rooms[0]!.x + rooms[0]!.width)).toBe(WALL_THICKNESS)
    expect(rooms[1]!.z).toBe(rooms[0]!.z)
    expect(findStructureErrors(rooms).size).toBe(0)
    // 같은 이름에는 번호를 붙인다.
    expect(rooms.map(({ name }) => name)).toEqual(['방 1', '방 2'])
  })

  it('문·창을 벽 위 위치로 바꾸고, 좁으면 최소 폭으로 넓히고, 겹치면 버린다', () => {
    const [room] = toRooms(
      layout([
        {
          name: '방',
          x: 100,
          y: 100,
          w: 400,
          h: 600,
          openings: [
            { type: 'window', wall: 'south', from: 200, to: 400, hinge: 'start', swing: 'in' },
            { type: 'door', wall: 'south', from: 380, to: 450, hinge: 'start', swing: 'in' },
            { type: 'door', wall: 'west', from: 300, to: 302, hinge: 'end', swing: 'out' },
          ],
        },
      ]),
      image,
      10,
    )
    // 창: x 200~400px = 2000~4000mm, 방 안쪽 왼쪽은 1060mm
    // 문: y 300~302 → z 1500~1510mm(너무 좁음) → 가운데를 지켜 300mm로, 방 안쪽 위쪽 560mm에서 잰다.
    // 문은 AI가 읽은 경첩·열리는 쪽을 지키고, 창에는 붙이지 않는다.
    expect(room!.openings).toEqual([
      { type: 'door', wall: 'west', offset: 800, width: 300, hinge: 'end', swing: 'out' },
      { type: 'window', wall: 'south', offset: 2000 - (1000 + WALL_THICKNESS / 2), width: 2000 },
    ])
    expect(findStructureErrors([room!]).size).toBe(0)
  })

  it('벽장·덕트처럼 너무 작은 방은 버린다', () => {
    const rooms = toRooms(
      layout([
        { name: 'PS', x: 100, y: 100, w: 5, h: 5, openings: [] },
        { name: '욕실', x: 300, y: 100, w: 200, h: 400, openings: [] },
      ]),
      image,
      10,
    )
    expect(rooms.map(({ name }) => name)).toEqual(['욕실'])
  })
})

describe('한 공간을 나눈 사각형과 문 종류', () => {
  it('같은 space 번호끼리 맞닿은 방은 벽 없이 잇고, 문 종류를 옮긴다', () => {
    const rooms = toRooms(
      layout([
        {
          name: '거실',
          x: 100,
          y: 100,
          w: 400,
          h: 600,
          space: 1,
          openings: [
            {
              type: 'door',
              wall: 'west',
              from: 300,
              to: 400,
              hinge: 'end',
              swing: 'in',
              door: 'sliding',
            },
            {
              type: 'door',
              wall: 'south',
              from: 200,
              to: 300,
              hinge: 'start',
              swing: 'in',
              door: 'swing',
            },
          ],
        },
        { name: '주방', x: 500, y: 100, w: 300, h: 300, space: 1, openings: [] },
        { name: '방', x: 500, y: 400, w: 300, h: 300, space: 0, openings: [] },
      ]),
      image,
      10,
    )
    const [living, kitchen, bedroom] = rooms
    expect(living?.openTo).toEqual([kitchen?.id])
    expect(kitchen?.openTo).toEqual([living?.id])
    expect(bedroom?.openTo).toBeUndefined()
    expect(living?.openings.map(({ doorType }) => doorType)).toEqual(['sliding', undefined])
  })

  it('space 번호가 없어도 맞닿은 거실·주방·복도 사이에 문이 없으면 벽 없이 잇는다', () => {
    const rooms = toRooms(
      layout([
        { name: '거실', x: 100, y: 100, w: 400, h: 600, space: 0, openings: [] },
        { name: '주방', x: 500, y: 100, w: 300, h: 300, space: 0, openings: [] },
        {
          name: '복도',
          x: 500,
          y: 400,
          w: 300,
          h: 300,
          space: 0,
          // 거실과 맞닿은 벽에 문이 있으면 따로 나뉜 공간이다.
          openings: [
            {
              type: 'door',
              wall: 'west',
              from: 500,
              to: 600,
              hinge: 'start',
              swing: 'in',
              door: 'swing',
            },
          ],
        },
        { name: '침실', x: 800, y: 100, w: 150, h: 600, space: 0, openings: [] },
      ]),
      image,
      10,
    )
    const [living, kitchen, hall, bedroom] = rooms
    expect(living?.openTo).toEqual([kitchen?.id])
    expect(kitchen?.openTo).toEqual([living?.id, hall?.id])
    expect(hall?.openTo).toEqual([kitchen?.id])
    expect(bedroom?.openTo).toBeUndefined()
  })

  it('1.3m보다 넓은 여닫이는 미닫이로 본다', () => {
    const [room] = toRooms(
      layout([
        {
          name: '거실',
          x: 100,
          y: 100,
          w: 500,
          h: 600,
          space: 0,
          openings: [
            {
              type: 'door',
              wall: 'south',
              from: 150,
              to: 300,
              hinge: 'start',
              swing: 'out',
              door: 'swing',
            },
            {
              type: 'door',
              wall: 'north',
              from: 200,
              to: 290,
              hinge: 'start',
              swing: 'in',
              door: 'swing',
            },
          ],
        },
      ]),
      image,
      10,
    )
    expect(room?.openings.map(({ wall, width, doorType }) => [wall, width, doorType])).toEqual([
      ['south', 1500, 'sliding'],
      ['north', 900, undefined],
    ])
  })

  it('잇고 끊을 때 양쪽 기록을 맞추고, 지운 방과의 연결도 지운다', () => {
    const base = toRooms(
      layout([
        // 공용 공간(거실·주방)은 저절로 이어지므로 따로 나뉜 방으로 확인한다.
        { name: '방', x: 100, y: 100, w: 400, h: 600, openings: [] },
        { name: '서재', x: 500, y: 100, w: 300, h: 300, openings: [] },
      ]),
      image,
      10,
    )
    const [a, b] = base.map(({ id }) => id) as [string, string]
    const joined = setOpenBetween(base, a, b, true)
    expect(joined[0]?.openTo).toEqual([b])
    const cut = setOpenBetween(setOpenBetween(joined, b, a, true), a, b, false)
    expect(cut.every(({ openTo }) => openTo === undefined)).toBe(true)
    expect(removeRoomFrom(joined, b)).toEqual([{ ...base[0] }])
  })
})
