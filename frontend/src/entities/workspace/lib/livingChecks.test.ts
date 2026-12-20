import { describe, expect, it } from 'vitest'

import type { Furniture, Room } from '../model/types'
import { findLivingIssues } from './livingChecks'

/** 남쪽(가로 1500~2400)과 동쪽(세로 1000~1900)에 문이 있는 4m × 3m 거실 */
const livingRoom = (overrides: Partial<Room> = {}): Room => ({
  id: 'living',
  name: '거실',
  x: 0,
  z: 0,
  width: 4000,
  depth: 3000,
  height: 2300,
  openings: [
    { type: 'door', wall: 'south', offset: 1500, width: 900 },
    { type: 'door', wall: 'east', offset: 1000, width: 900 },
  ],
  ...overrides,
})

let number = 0
const item = (overrides: Partial<Furniture>): Furniture => ({
  id: `item-${++number}`,
  number,
  kind: 'shelf',
  name: '가구',
  status: 'OWNED',
  width: 1000,
  depth: 400,
  height: 1800,
  x: 1000,
  z: 1000,
  rotation: 0,
  ...overrides,
})

describe('지나갈 길', () => {
  it('빈 방은 문과 문 사이에 넓은 길이 있다', () => {
    const report = findLivingIssues({ rooms: [livingRoom()], furniture: [] })

    expect(report.rooms.size).toBe(0)
    expect(report.paths).toHaveLength(1)
    expect(report.paths[0]!.narrow.every((narrow) => !narrow)).toBe(true)
  })

  it('방을 가로지르는 가구가 길을 막으면 알린다', () => {
    const wall = item({ width: 4000, x: 2000, z: 2200 })

    const report = findLivingIssues({ rooms: [livingRoom()], furniture: [wall] })

    expect(report.rooms.get('living')).toEqual([
      { type: 'blocked', message: '남쪽 문에서 동쪽 문으로 지나갈 길이 없어요' },
    ])
    expect(report.paths).toHaveLength(0)
  })

  it('70cm만 남으면 지나갈 수는 있지만 좁다고 알린다', () => {
    const shelf = item({ width: 3300, x: 1650, z: 2200 })

    const report = findLivingIssues({ rooms: [livingRoom()], furniture: [shelf] })

    expect(report.rooms.get('living')).toEqual([
      { type: 'narrow', message: '남쪽 문에서 동쪽 문으로 가는 길이 80cm보다 좁아요' },
    ])
    expect(report.paths[0]!.narrow).toContain(true)
  })

  it('러그는 밟고 지나갈 수 있다', () => {
    const rug = item({ kind: 'rug', width: 4000, depth: 1200, height: 10, x: 2000, z: 2200 })

    expect(findLivingIssues({ rooms: [livingRoom()], furniture: [rug] }).rooms.size).toBe(0)
  })

  it('옆방이 낸 문도 그 방의 문으로 본다', () => {
    const left = livingRoom({
      id: 'left',
      name: '거실',
      openings: [
        { type: 'door', wall: 'south', offset: 1500, width: 900 },
        { type: 'door', wall: 'east', offset: 1000, width: 900 },
      ],
    })
    const right = livingRoom({
      id: 'right',
      name: '안방',
      x: 4120,
      openings: [{ type: 'door', wall: 'south', offset: 1000, width: 900 }],
    })
    const block = item({ width: 4000, x: 6120, z: 1700, depth: 600 })

    const report = findLivingIssues({ rooms: [left, right], furniture: [block] })

    expect(report.rooms.get('right')).toEqual([
      { type: 'blocked', message: '남쪽 문에서 거실 쪽 문으로 지나갈 길이 없어요' },
    ])
    expect(report.rooms.get('left')).toBeUndefined()
  })

  it('문이 없는 방은 길을 따지지 않는다', () => {
    const room = livingRoom({ openings: [] })

    const report = findLivingIssues({ rooms: [room], furniture: [item({ kind: 'wardrobe' })] })

    expect(report.rooms.size).toBe(0)
    expect(report.furniture.size).toBe(0)
  })
})

describe('가구 앞 공간', () => {
  it('정면이 벽을 보는 옷장은 앞에 설 자리가 없다', () => {
    const facingWall = item({ kind: 'wardrobe', x: 1000, z: 300, depth: 600, rotation: 180 })

    const report = findLivingIssues({ rooms: [livingRoom()], furniture: [facingWall] })

    expect(report.furniture.get(facingWall.id)).toEqual([
      { type: 'access', message: '앞에 설 자리가 없어요' },
    ])
  })

  it('정면이 방 안을 보면 괜찮다', () => {
    const wardrobe = item({ kind: 'wardrobe', x: 1000, z: 300, depth: 600, rotation: 0 })

    expect(findLivingIssues({ rooms: [livingRoom()], furniture: [wardrobe] }).furniture.size).toBe(0)
  })

  it('침대는 어느 쪽으로든 다가갈 수 있으면 된다', () => {
    const bed = item({ kind: 'bed', width: 1500, depth: 2000, height: 450, x: 750, z: 1000 })

    expect(findLivingIssues({ rooms: [livingRoom()], furniture: [bed] }).furniture.size).toBe(0)
  })

  it('가구에 막혀 문에서 닿지 않는 냉장고를 알린다', () => {
    // 왼쪽 아래 구석을 선반 두 개로 막고 그 안에 냉장고를 둔다.
    const fridge = item({ kind: 'fridge', width: 700, depth: 700, x: 350, z: 2650 })
    const top = item({ width: 1400, depth: 300, x: 700, z: 1850 })
    const side = item({ width: 300, depth: 1000, x: 1550, z: 2500 })

    const report = findLivingIssues({ rooms: [livingRoom()], furniture: [fridge, top, side] })

    expect(report.furniture.get(fridge.id)).toEqual([
      { type: 'access', message: '앞에 설 자리가 없어요' },
    ])
  })
})

describe('콘센트 거리', () => {
  const withOutlet = livingRoom({ outlets: [{ wall: 'north', offset: 200 }] })

  it('콘센트를 하나도 넣지 않았으면 따지지 않는다', () => {
    const tv = item({ kind: 'tv', x: 3500, z: 300 })

    const report = findLivingIssues({ rooms: [livingRoom()], furniture: [tv] })

    expect(report.checksPower).toBe(false)
    expect(report.furniture.size).toBe(0)
  })

  it('전원선 길이보다 멀면 멀티탭이 필요하다고 알린다', () => {
    const tv = item({ kind: 'tv', width: 1200, x: 3500, z: 300 })

    const report = findLivingIssues({ rooms: [withOutlet], furniture: [tv] })

    expect(report.furniture.get(tv.id)).toEqual([
      { type: 'power', message: '가까운 콘센트까지 2.7m라 멀티탭이 필요해요' },
    ])
  })

  it('가까우면 괜찮고, 전기가 필요 없는 가구는 보지 않는다', () => {
    const tv = item({ kind: 'tv', width: 1200, x: 800, z: 300 })
    const shelf = item({ x: 3500, z: 300 })

    expect(findLivingIssues({ rooms: [withOutlet], furniture: [tv, shelf] }).furniture.size).toBe(0)
  })

  it('다른 방에만 콘센트가 있으면 이 방에는 없다고 알린다', () => {
    const other = livingRoom({ id: 'other', name: '안방', x: 10000, outlets: [{ wall: 'north', offset: 100 }] })
    const washer = item({ kind: 'washer', width: 600, depth: 600, x: 2000, z: 1500 })

    const report = findLivingIssues({ rooms: [livingRoom(), other], furniture: [washer] })

    expect(report.furniture.get(washer.id)).toEqual([
      { type: 'power', message: '거실에 콘센트가 없어요' },
    ])
  })
})
