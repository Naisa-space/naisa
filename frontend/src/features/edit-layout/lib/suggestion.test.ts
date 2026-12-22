import { readFileSync } from 'node:fs'

import { describe, expect, it } from 'vitest'

import { findPlacementIssues, type Page } from '@/entities/workspace'

import { MAX_MOVES, placeSuggestion, readSuggestion } from './suggestion'

/** 챗봇(B)이 추천을 만들 때 같은 파일로 형식을 검사할 수 있게 서버 테스트 자원에 둔다. */
const example = JSON.parse(
  readFileSync(
    new URL('../../../../../backend/src/test/resources/placement-suggestion.json', import.meta.url),
    'utf8',
  ),
) as {
  page: Page
  issuesBefore: Record<string, string[]>
  cases: {
    name: string
    suggestion: unknown
    moved?: string[]
    missing?: string[]
    issues?: Record<string, string[]>
    positions?: Record<string, { x: number; z: number; rotation: number }>
    error?: string
  }[]
}

const messages = (page: Page) =>
  Object.fromEntries(
    [...findPlacementIssues(page)].map(([id, list]) => [id, list.map(({ message }) => message)]),
  )

describe('AI 배치 추천(챗봇과 같은 예시)', () => {
  it('예시의 지금 배치는 소파가 문을 막는다', () => {
    expect(messages(example.page)).toEqual(example.issuesBefore)
  })

  it.each(example.cases)('$name', ({ suggestion, moved, missing, issues, positions, error }) => {
    const read = readSuggestion(suggestion)
    if (error) {
      expect(read).toEqual({ error })
      return
    }
    expect(read.error).toBeUndefined()
    const placed = placeSuggestion(example.page, read.suggestion!)
    expect(placed.moved).toEqual(moved)
    expect(placed.missing).toEqual(missing)
    expect(messages(placed.page)).toEqual(issues)
    for (const [id, position] of Object.entries(positions ?? {}))
      expect(placed.page.furniture.find((item) => item.id === id)).toMatchObject(position)
  })
})

describe('AI 배치 추천 읽기', () => {
  const move = { furnitureId: 'sofa', x: 0, z: 0, rotation: 0 }

  it('추천이 아니면 읽지 않는다', () => {
    expect(readSuggestion('소파를 옮기세요')).toEqual({ error: '추천 형식이 아니에요.' })
    expect(readSuggestion(null)).toEqual({ error: '추천 형식이 아니에요.' })
  })

  it('주제는 추천안 이름에 쓰려고 읽고, 틀리면 읽지 않는다', () => {
    expect(readSuggestion({ pageId: 'p', topic: ' 풍수 ', moves: [move] }).suggestion?.topic).toBe('풍수')
    expect(readSuggestion({ pageId: 'p', moves: [move] }).suggestion).not.toHaveProperty('topic')
    expect(readSuggestion({ pageId: 'p', topic: 3, moves: [move] }).error).toMatch(/주제/)
    expect(readSuggestion({ pageId: 'p', topic: '가'.repeat(11), moves: [move] }).error).toMatch(/주제/)
  })

  it('MIBT 취향 이름은 읽고, 틀리면 추천은 두고 취향만 뺀다', () => {
    const read = (mibt: unknown) => readSuggestion({ pageId: 'p', mibt, moves: [move] }).suggestion
    expect(read({ name: ' 내추럴 우드 ', source: 'PROJECT' })?.mibt).toBe('내추럴 우드')
    expect(read(undefined)).not.toHaveProperty('mibt')
    expect(read('내추럴')).not.toHaveProperty('mibt')
    expect(read({ name: '가'.repeat(61) })).not.toHaveProperty('mibt')
  })

  it('요약이 없으면 빈 글로 둔다', () => {
    expect(readSuggestion({ pageId: 'p', moves: [move] }).suggestion?.summary).toBe('')
  })

  it('너무 많이 옮기거나 너무 먼 좌표는 읽지 않는다', () => {
    const many = Array.from({ length: MAX_MOVES + 1 }, (_, index) => ({
      ...move,
      furnitureId: `${index}`,
    }))
    expect(readSuggestion({ pageId: 'p', moves: many }).error).toBe(
      `한 번에 가구 ${MAX_MOVES}개까지 옮길 수 있어요.`,
    )
    expect(readSuggestion({ pageId: 'p', moves: [{ ...move, x: 1e9 }] }).error).toBe(
      '1번째 가구의 위치가 숫자가 아니에요.',
    )
    expect(readSuggestion({ pageId: 'p', moves: [{ ...move, z: Number.NaN }] }).error).toBe(
      '1번째 가구의 위치가 숫자가 아니에요.',
    )
  })

  it('이유가 있으면 남기고 모르는 값은 버린다', () => {
    const read = readSuggestion({
      pageId: 'p',
      moves: [{ ...move, reason: '문 앞을 비워요', color: 'red' }],
    })
    expect(read.suggestion?.moves).toEqual([{ ...move, reason: '문 앞을 비워요' }])
  })

  it('같은 자리로 옮기는 가구는 그대로 둔다', () => {
    const sofa = example.page.furniture[0]!
    const { page, moved } = placeSuggestion(example.page, {
      pageId: example.page.id,
      summary: '',
      moves: [{ furnitureId: sofa.id, x: sofa.x, z: sofa.z, rotation: sofa.rotation }],
      adds: [],
    })
    expect(page.furniture[0]).toBe(sofa)
    expect(moved).toEqual([])
  })

  const bed = {
    kind: 'bed',
    name: ' 퀸 침대 ',
    width: 1600.4,
    depth: 2100,
    height: 1000,
    x: 1200,
    z: 1500,
    rotation: 90,
    reason: '문 열리는 쪽을 피해요',
  }

  it('맡긴 추천의 새 가구는 구매 예정으로 기존 가구 뒤에 놓는다', () => {
    const read = readSuggestion({ pageId: example.page.id, moves: [], adds: [bed] })
    expect(read.error).toBeUndefined()
    const [added] = read.suggestion!.adds
    expect(added).toMatchObject({ kind: 'bed', name: '퀸 침대', width: 1600, rotation: 90 })
    expect(added!.id).toBeTruthy()

    const { page, added: ids } = placeSuggestion(example.page, read.suggestion!)
    const last = Math.max(...example.page.furniture.map(({ number }) => number))
    expect(ids).toEqual([added!.id])
    expect(page.furniture).toHaveLength(example.page.furniture.length + 1)
    expect(page.furniture.at(-1)).toMatchObject({ id: added!.id, status: 'PLANNED', number: last + 1 })
    expect(page.furniture.at(-1)).not.toHaveProperty('reason')
  })

  it('새 가구가 저장 형식에 맞지 않으면 추천을 읽지 않는다', () => {
    const read = (change: object) =>
      readSuggestion({ pageId: 'p', moves: [], adds: [{ ...bed, ...change }] }).error
    expect(read({ kind: 'piano' })).toMatch(/종류/)
    expect(read({ name: '가'.repeat(31) })).toMatch(/이름/)
    expect(read({ width: 0 })).toMatch(/크기/)
    expect(read({ x: '1200' })).toMatch(/위치/)
    expect(read({ rotation: 45 })).toMatch(/회전/)
    expect(readSuggestion({ pageId: 'p', moves: [], adds: [] }).error).toMatch(/가구가 없어요/)
  })
})
