import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  conversationTitle,
  loadGeneralChats,
  MAX_CONVERSATIONS,
  MAX_MESSAGES,
  saveGeneralChats,
  type GeneralConversation,
} from './generalChats'

const conversation = (id: string, updatedAt: string, count = 2): GeneralConversation => ({
  id,
  title: id,
  updatedAt,
  messages: Array.from({ length: count }, (_, index) => ({
    role: index % 2 ? ('ASSISTANT' as const) : ('USER' as const),
    content: `말 ${index}`,
  })),
})

beforeEach(() => {
  const data = new Map<string, string>()
  vi.stubGlobal('localStorage', {
    getItem: (key: string) => data.get(key) ?? null,
    setItem: (key: string, value: string) => data.set(key, value),
  })
})
afterEach(() => vi.unstubAllGlobals())

describe('일반 상담 대화 저장', () => {
  it('사용자별로 저장하고 최근 대화부터 읽는다', () => {
    saveGeneralChats(7, [conversation('a', '2026-12-20T00:00:00Z'), conversation('b', '2026-12-22T00:00:00Z')])

    expect(loadGeneralChats(7).map(({ id }) => id)).toEqual(['b', 'a'])
    expect(loadGeneralChats(8)).toEqual([])
  })

  it('대화 수와 대화마다 말 수를 제한한다', () => {
    const many = Array.from({ length: MAX_CONVERSATIONS + 5 }, (_, index) =>
      conversation(`c${index}`, `2026-12-${String(10 + (index % 18)).padStart(2, '0')}T00:00:00Z`, MAX_MESSAGES + 4),
    )
    saveGeneralChats(7, many)

    const loaded = loadGeneralChats(7)
    expect(loaded).toHaveLength(MAX_CONVERSATIONS)
    expect(loaded[0]!.messages).toHaveLength(MAX_MESSAGES)
  })

  it('형식이 틀린 저장값은 버린다', () => {
    localStorage.setItem('naisa:general-chat:v1:7', JSON.stringify([{ id: 1 }, conversation('ok', '2026-12-22T00:00:00Z')]))
    expect(loadGeneralChats(7).map(({ id }) => id)).toEqual(['ok'])
    localStorage.setItem('naisa:general-chat:v1:7', '{')
    expect(loadGeneralChats(7)).toEqual([])
  })

  it('첫 질문을 대화 이름으로 쓰고 길면 줄인다', () => {
    expect(conversationTitle([{ role: 'USER', content: '  현관에   거울? ' }])).toBe('현관에 거울?')
    expect(conversationTitle([{ role: 'USER', content: '가'.repeat(40) }])).toBe(`${'가'.repeat(30)}…`)
    expect(conversationTitle([])).toBe('새 대화')
  })
})
