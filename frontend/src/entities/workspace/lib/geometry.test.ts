import { readFileSync } from 'node:fs'

import { describe, expect, it } from 'vitest'

import { createSamplePlan } from '../model/sample'
import type { Furniture, Page, Room } from '../model/types'
import {
  doorAreas,
  doorSwingPath,
  findPlacementIssues,
  findRoomAt,
  footprint,
  formatSize,
  keepInRoom,
  nextDoorDirection,
  snapFurniture,
  snapPosition,
} from './geometry'

const room: Room = {
  id: 'room',
  name: '거실',
  x: 0,
  z: 0,
  width: 4000,
  depth: 3000,
  height: 2300,
  openings: [{ type: 'door', wall: 'south', offset: 0, width: 900 }],
}

const item = (id: string, override: Partial<Furniture> = {}): Furniture => ({
  id,
  number: 1,
  kind: 'desk',
  name: '책상',
  status: 'OWNED',
  width: 1200,
  depth: 600,
  height: 730,
  x: 2000,
  z: 1000,
  rotation: 0,
  ...override,
})

const messages = (furniture: Furniture[], id: string) =>
  (findPlacementIssues({ rooms: [room], furniture }).get(id) ?? []).map(({ message }) => message)

/** 서버(PlacementRules)도 같은 파일로 검사한다. 남이사 AI에 화면과 같은 간섭 결과를 넘기기 위해서다. */
const examples = JSON.parse(
  readFileSync(
    new URL('../../../../../backend/src/test/resources/placement-issues.json', import.meta.url),
    'utf8',
  ),
) as {
  name: string
  page: Pick<Page, 'rooms' | 'furniture'>
  issues: Record<string, string[]>
  roomOf: Record<string, string | null>
}[]

describe('배치 간섭 검사(서버와 같은 예시)', () => {
  it.each(examples)('$name', ({ page, issues, roomOf }) => {
    const found = findPlacementIssues(page)
    expect(
      Object.fromEntries([...found].map(([id, list]) => [id, list.map(({ message }) => message)])),
    ).toEqual(issues)
    expect(
      Object.fromEntries(
        page.furniture.map((item) => [item.id, findRoomAt(item, page.rooms)?.id ?? null]),
      ),
    ).toEqual(roomOf)
  })
})

describe('배치 간섭 검사', () => {
  it('90도 돌리면 가로와 깊이가 바뀐다', () => {
    expect(footprint(item('a', { rotation: 90 }))).toEqual({
      left: 1700,
      right: 2300,
      top: 400,
      bottom: 1600,
    })
  })

  it('맞닿은 가구는 허용하고 겹치면 양쪽에 알린다', () => {
    const a = item('a')
    expect(messages([a, item('b', { z: 1600 })], 'a')).toEqual([])
    const overlapped = [a, item('b', { z: 1599, number: 2, name: '침대' })]
    expect(messages(overlapped, 'a')).toEqual(['02 침대 자리와 겹쳐요'])
    expect(messages(overlapped, 'b')).toEqual(['01 책상 자리와 겹쳐요'])
  })

  it('러그 위에는 가구를 올릴 수 있다', () => {
    expect(messages([item('a'), item('rug', { kind: 'rug', height: 15 })], 'a')).toEqual([])
  })

  it('벽에 붙는 것은 되고 넘으면 알린다', () => {
    expect(messages([item('a', { x: 600, z: 300 })], 'a')).toEqual([])
    expect(messages([item('a', { x: 599, z: 300 })], 'a')).toHaveLength(1)
  })

  it('문이 열리는 자리를 막으면 알린다', () => {
    expect(messages([item('a', { x: 700, z: 2600 })], 'a')).toEqual(['거실 문이 열리는 자리예요'])
  })

  it('예시 평면도에는 간섭이 없다', () => {
    expect([...findPlacementIssues(createSamplePlan()).values()]).toEqual([])
  })
})

it('치수는 가로 × 깊이 × 높이 순서로 쓴다', () => {
  expect(formatSize({ width: 2200, depth: 900, height: 840 })).toBe('2,200 × 900 × 840 mm')
})

it('50mm 간격에 맞추고 벽 가까이에서는 벽에 붙인다', () => {
  expect(snapPosition(item('a', { x: 2012, z: 1038 }), [room])).toEqual({ x: 2000, z: 1050 })
  expect(snapPosition(item('a', { x: 660, z: 260 }), [room])).toEqual({ x: 600, z: 300 })
})

describe('가구 맞춤(스냅)', () => {
  // 책상 1200 × 600. 기준 책상은 x 1400~2600, z 700~1300에 있다.
  const anchor = item('anchor', { x: 2000, z: 1000 })

  it('벽에서 150mm 안이면 벽에 딱 붙이고 벽을 따라 기준선을 그린다', () => {
    const { x, z, guides } = snapFurniture(item('a', { x: 740, z: 2000 }), [room])
    expect({ x, z }).toEqual({ x: 600, z: 2000 })
    expect(guides).toEqual([{ axis: 'x', at: 0, from: 0, to: 3000, target: 'wall' }])
  })

  it('다른 가구 옆에 가까우면 맞닿게 붙이고 윗선을 맞춘다', () => {
    const { x, z, guides } = snapFurniture(item('a', { x: 3260, z: 1020 }), [room], [anchor])
    // 내 왼쪽(2660)을 상대 오른쪽(2600)에, 내 위쪽(720)을 상대 위쪽(700)에 맞춘다.
    expect({ x, z }).toEqual({ x: 3200, z: 1000 })
    expect(guides).toContainEqual({ axis: 'x', at: 2600, from: 700, to: 1300, target: 'furniture' })
    expect(guides).toContainEqual({ axis: 'z', at: 700, from: 1400, to: 3800, target: 'furniture' })
  })

  it('반대 축으로 멀리 떨어진 가구나 자기 자신에는 맞추지 않는다', () => {
    const far = item('far', { x: 2000, z: 2800, depth: 200 })
    const moving = item('a', { x: 2030, z: 1000 })
    // far와는 z 간격이 1500mm를 넘지 않지만, 자기 자신(같은 id)은 빼고 본다.
    const self = snapFurniture(moving, [room], [moving])
    expect(self.guides).toEqual([])
    expect({ x: self.x, z: self.z }).toEqual({ x: 2050, z: 1000 })
    const tall = { ...room, depth: 9000 }
    const distant = item('d', { x: 2000, z: 8000 })
    expect(snapFurniture(moving, [tall], [distant]).guides).toEqual([])
    expect(snapFurniture(moving, [room], [far]).guides).toContainEqual(
      expect.objectContaining({ axis: 'x', target: 'furniture' }),
    )
  })

  it('다른 방의 가구에는 맞추지 않는다', () => {
    const next: Room = { ...room, id: 'next', x: 4120 }
    const other = item('o', { x: 4720, z: 1000 })
    const { guides } = snapFurniture(item('a', { x: 3330, z: 1500 }), [room, next], [other])
    expect(guides.every(({ target }) => target === 'wall')).toBe(true)
  })
})

it('벽에 붙은 가구를 돌려도 방 안에 남는다', () => {
  expect(keepInRoom(item('a', { x: 300, z: 2000 }), [room])).toEqual({ x: 600, z: 2000 })
})

describe('문 열리는 방향', () => {
  const box: Room = {
    id: 'box',
    name: '방',
    x: 0,
    z: 0,
    width: 3000,
    depth: 3000,
    height: 2300,
    openings: [],
  }
  const door = { type: 'door', wall: 'south', offset: 1000, width: 900 } as const

  it('정하지 않은 문은 안쪽으로, 경첩은 시작 쪽이다', () => {
    expect(doorSwingPath(box, door)).toBe('M 1000 3000 L 1000 2100 A 900 900 0 0 1 1900 3000')
    expect(doorAreas({ ...box, openings: [door] })).toEqual([
      { left: 1000, top: 2100, right: 1900, bottom: 3000 },
    ])
  })

  it('바깥으로 열리면 벽 너머에서 열린다', () => {
    const out = { ...door, hinge: 'end', swing: 'out' } as const
    expect(doorSwingPath(box, out)).toBe('M 1900 3120 L 1900 4020 A 900 900 0 0 1 1000 3120')
    expect(doorAreas({ ...box, openings: [out] })).toEqual([
      { left: 1000, top: 3120, right: 1900, bottom: 4020 },
    ])
  })

  it('방향을 네 가지로 돌아가며 바꾼다', () => {
    const seen = [nextDoorDirection(door)]
    for (let i = 0; i < 3; i++) seen.push(nextDoorDirection({ ...door, ...seen.at(-1) }))
    expect(seen).toEqual([
      { hinge: 'end', swing: 'in' },
      { hinge: 'end', swing: 'out' },
      { hinge: 'start', swing: 'out' },
      { hinge: 'start', swing: 'in' },
    ])
  })
})
