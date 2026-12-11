import { readFileSync } from 'node:fs'

import { describe, expect, it } from 'vitest'

import { createPage } from '../model/page'
import { createSamplePlan } from '../model/sample'
import type { Page } from '../model/types'
import { appendOperations, applyOperations, diffPages, type EditOperation } from './operations'

const examples = JSON.parse(
  readFileSync(
    new URL('../../../../../backend/src/test/resources/workspace-operations.json', import.meta.url),
    'utf8',
  ),
) as { name: string; pages: Page[]; operations: EditOperation[]; expected: Page[] }[]

describe('편집 적용(서버와 같은 예시)', () => {
  it.each(examples)('$name', ({ pages, operations, expected }) => {
    expect(applyOperations(pages, operations)).toEqual(expected)
  })
})

describe('편집 만들기', () => {
  const home = createPage('거실 안', createSamplePlan())

  it('바뀐 속성만 담는다', () => {
    const [sofa, ...rest] = home.furniture
    const next = [{ ...home, furniture: [{ ...sofa!, x: 10 }, ...rest] }]
    expect(diffPages([home], next)).toEqual([
      { type: 'set', target: 'furniture', pageId: home.id, id: sofa!.id, value: { x: 10 } },
    ])
  })

  it('모든 페이지를 바꿔도 적용한 결과가 같다', () => {
    const before = [home, createPage('둘째')]
    const after = [createPage('새 첫째', home), createPage('새 둘째')]
    expect(applyOperations(before, diffPages(before, after))).toEqual(after)
  })

  it('편집을 하나씩 나눠 적용해도 페이지가 0개가 되거나 50개를 넘지 않는다', () => {
    const before = Array.from({ length: 50 }, (_, i) => createPage(`${i}`))
    const cases = [
      [createPage('새 1'), createPage('새 2')],
      Array.from({ length: 50 }, (_, i) => createPage(`새 ${i}`)),
      [before[3]!, createPage('새')],
    ]
    for (const after of cases) {
      let current = before
      for (const operation of diffPages(before, after)) {
        current = applyOperations(current, [operation])
        expect(current.length).toBeGreaterThan(0)
        expect(current.length).toBeLessThanOrEqual(50)
      }
      expect(current).toEqual(after)
    }
  })

  it('가구를 모두 바꿀 때는 먼저 지워 한 페이지가 커지지 않게 한다', () => {
    const after = { ...home, furniture: createPage('새', createSamplePlan()).furniture }
    const types = diffPages([home], [after]).map(({ type }) => type)
    expect(types.lastIndexOf('remove')).toBeLessThan(types.indexOf('insert'))
  })

  it('추가·변경·삭제를 어떻게 섞어도 되돌리면 처음과 같다', () => {
    let seed = 7
    const random = (max: number) => (seed = (seed * 48271) % 2147483647) % max
    for (let round = 0; round < 300; round++) {
      const before = Array.from({ length: 1 + random(4) }, (_, i) => createPage(`${i}`, home))
      const after = before
        .filter((_, i) => i === 0 || random(3) > 0)
        .flatMap((page) => {
          const furniture = page.furniture
            .filter(() => random(4) > 0)
            .map((item) => (random(2) ? { ...item, x: random(5000), rotation: 90 as const } : item))
          const changed = { ...page, furniture, rooms: page.rooms.slice(random(2)) }
          return random(3) ? [changed] : [changed, createPage('추가', home)]
        })
      expect(applyOperations(before, diffPages(before, after))).toEqual(after)
      expect(applyOperations(after, diffPages(after, before))).toEqual(before)
    }
  })

  it('이어서 옮긴 편집은 하나로 합친다', () => {
    const move = (x: number): EditOperation => ({
      type: 'set',
      target: 'furniture',
      pageId: 'a',
      id: 's',
      value: { x },
    })
    expect(appendOperations([move(1)], [move(2), move(3)])).toEqual([move(3)])
  })
})
