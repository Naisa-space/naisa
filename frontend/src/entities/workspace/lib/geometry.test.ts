import { readFileSync } from 'node:fs'

import { describe, expect, it } from 'vitest'

import { createSamplePlan } from '../model/sample'
import type { Furniture, Page, Room } from '../model/types'
import {
  findPlacementIssues,
  findRoomAt,
  footprint,
  formatSize,
  keepInRoom,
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

it('벽에 붙은 가구를 돌려도 방 안에 남는다', () => {
  expect(keepInRoom(item('a', { x: 300, z: 2000 }), [room])).toEqual({ x: 600, z: 2000 })
})
