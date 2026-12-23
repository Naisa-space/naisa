import { describe, expect, it } from 'vitest'

import type { Opening, Room } from '../model/types'
import {
  covers,
  doorAreas,
  doorSymbol,
  keepInRoom,
  nextDoorDirection,
  openSpaces,
  openStrips,
  sharedEdge,
} from './geometry'
import { findLivingIssues } from './livingChecks'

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

describe('맞닿은 방과 이어진 공간', () => {
  const living = room('living', 0, 0, 3000, 3000, { openTo: ['hall'] })
  const hall = room('hall', 3120, 500, 2000, 2000)

  it('맞닿은 벽과 구간을 방 벽 기준으로 준다', () => {
    expect(sharedEdge(living, hall)).toEqual({ side: 'east', from: 500, to: 2500, gap: 120 })
    expect(sharedEdge(hall, living)).toEqual({ side: 'west', from: 0, to: 2000, gap: 120 })
    expect(sharedEdge(living, room('far', 4000, 0, 1000, 1000))).toBeUndefined()
  })

  it('이어진 두 방 사이 벽 자리를 바닥으로 준다', () => {
    expect(openStrips([living, hall])).toEqual([
      { left: 3000, right: 3120, top: 500, bottom: 2500 },
    ])
    expect(openStrips([{ ...living, openTo: [] }, hall])).toEqual([])
  })

  it('+자처럼 여러 방이 이어지면 한 공간으로 묶는다', () => {
    const center = room('center', 1000, 1000, 2000, 2000, { openTo: ['top', 'left'] })
    const top = room('top', 1500, 0, 1000, 880)
    const left = room('left', 0, 1500, 880, 1000)
    const alone = room('alone', 5000, 0, 1000, 1000)
    const spaces = openSpaces([center, top, left, alone])
    expect(spaces.map((space) => space.length).sort()).toEqual([1, 5])
  })

  it('사각형 여러 개가 빈틈없이 덮는지 본다', () => {
    const rects = [
      { left: 0, top: 0, right: 100, bottom: 100 },
      { left: 100, top: 20, right: 200, bottom: 80 },
    ]
    expect(covers(rects, { left: 50, top: 30, right: 150, bottom: 70 })).toBe(true)
    expect(covers(rects, { left: 50, top: 10, right: 150, bottom: 70 })).toBe(false)
  })

  it('돌린 가구가 이어진 공간 안에 있으면 한 방 안으로 밀어 넣지 않는다', () => {
    const sofa = {
      id: 's',
      number: 1,
      kind: 'sofa' as const,
      name: '소파',
      status: 'OWNED' as const,
      width: 1000,
      depth: 600,
      height: 800,
      x: 2900,
      z: 1500,
      rotation: 0 as const,
    }
    expect(keepInRoom(sofa, [living, hall])).toEqual({ x: 2900, z: 1500 })
    expect(keepInRoom(sofa, [{ ...living, openTo: [] }, hall])).toEqual({ x: 2500, z: 1500 })
  })

  it('동선 검사는 이어진 경계를 드나드는 곳으로 본다', () => {
    const door: Opening = { type: 'door', wall: 'west', offset: 1000, width: 900 }
    const report = findLivingIssues({
      rooms: [{ ...living, openings: [door] }, hall],
      furniture: [],
    })
    expect(report.paths.some(({ roomId }) => roomId === 'living')).toBe(true)
  })
})

describe('문 종류', () => {
  const base = room('r', 0, 0, 3000, 3000)
  const door = (extra: Partial<Opening>): Opening => ({
    type: 'door',
    wall: 'south',
    offset: 1000,
    width: 1000,
    ...extra,
  })
  const areaOf = (opening: Opening) => doorAreas({ ...base, openings: [opening] })

  it('문 종류마다 막는 깊이가 다르다', () => {
    expect(areaOf(door({}))).toEqual([{ left: 1000, right: 2000, top: 2000, bottom: 3000 }])
    expect(areaOf(door({ doorType: 'double' }))).toEqual([
      { left: 1000, right: 2000, top: 2500, bottom: 3000 },
    ])
    expect(areaOf(door({ doorType: 'folding', wall: 'east', offset: 0 }))).toEqual([
      { left: 2500, right: 3000, top: 0, bottom: 1000 },
    ])
    expect(areaOf(door({ doorType: 'sliding' }))).toEqual([])
    expect(areaOf(door({ doorType: 'open' }))).toEqual([])
  })

  it('도면 기호: 여닫이는 호, 양여닫이는 호 두 개, 미닫이는 실선, 출입구는 없음', () => {
    expect(doorSymbol(base, door({})).d.match(/A /g)).toHaveLength(1)
    expect(doorSymbol(base, door({ doorType: 'double' })).d.match(/A /g)).toHaveLength(2)
    expect(doorSymbol(base, door({ doorType: 'sliding' }))).toMatchObject({ solid: true })
    expect(doorSymbol(base, door({ doorType: 'folding' })).d).not.toContain('A ')
    expect(doorSymbol(base, door({ doorType: 'open' })).d).toBe('')
  })

  it('방향 바꾸기는 문 종류에 맞는 것만 바꾼다', () => {
    expect(nextDoorDirection(door({ doorType: 'sliding' }))).toEqual({ hinge: 'end', swing: 'in' })
    expect(nextDoorDirection(door({ doorType: 'double' }))).toEqual({
      hinge: 'start',
      swing: 'out',
    })
    expect(nextDoorDirection(door({}))).toEqual({ hinge: 'end', swing: 'in' })
  })
})
