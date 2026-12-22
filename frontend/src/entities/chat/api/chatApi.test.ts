import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient, ensureAccessToken } from '@/shared/api'

import { createConversation, streamChat, streamGeneralChat } from './chatApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn() },
  clearAccessToken: vi.fn(),
  ensureAccessToken: vi.fn(async (force: boolean) => (force ? 'fresh-token' : 'access-token')),
  getAuthGeneration: vi.fn(() => 1),
  getAccessTokenSubject: vi.fn(() => '7'),
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

function sse(body: string, status = 200) {
  return new Response(body, {
    status,
    headers: { 'Content-Type': 'text/event-stream' },
  })
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('streamChat', () => {
  it('passes the task abort signal to conversation creation', async () => {
    const controller = new AbortController()
    vi.mocked(apiClient.post).mockResolvedValue({ data: { data: { id: 3, title: 'new' } } })

    await createConversation(2, controller.signal)

    expect(apiClient.post).toHaveBeenCalledWith(
      '/projects/2/ai/conversations',
      null,
      expect.objectContaining({ signal: controller.signal }),
    )
  })

  it('JWT와 CSRF 헤더로 SSE 델타와 완료 이벤트를 전달한다', async () => {
    const fetchMock = vi.fn(async () =>
      sse(
        'event: message\ndata: {"conversationId":3,"delta":"안녕"}\n\n' +
          'event: done\ndata: {"conversationId":3,"messageId":9,"inputTokens":4,"outputTokens":2}\n\n',
      ),
    )
    vi.stubGlobal('fetch', fetchMock)
    const onDelta = vi.fn()
    const onDone = vi.fn()

    await streamChat(2, 3, '질문', 'request-1', {
      signal: new AbortController().signal,
      onDelta,
      onDone,
    })

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/projects/2/ai/conversations/3/messages:stream',
      expect.objectContaining({
        method: 'POST',
        headers: expect.objectContaining({
          Authorization: 'Bearer access-token',
          'X-XSRF-TOKEN': 'csrf-token',
        }),
      }),
    )
    expect(onDelta).toHaveBeenCalledWith({ conversationId: 3, delta: '안녕' })
    expect(onDone).toHaveBeenCalledWith({
      conversationId: 3,
      messageId: 9,
      inputTokens: 4,
      outputTokens: 2,
    })
  })

  it('배치 추천 이벤트는 형식 검사 없이 받는 쪽에 넘기고, 받는 쪽이 없으면 버린다', async () => {
    const body =
      'event: suggestion\ndata: {"pageId":"page-1","summary":"요약","moves":[]}\n\n' +
      'event: done\ndata: {"conversationId":3,"messageId":9,"inputTokens":4,"outputTokens":2}\n\n'
    vi.stubGlobal('fetch', vi.fn(async () => sse(body)))
    const onSuggestion = vi.fn()

    await streamChat(2, 3, '질문', 'request-1', {
      signal: new AbortController().signal,
      onDelta: vi.fn(),
      onDone: vi.fn(),
      onSuggestion,
    })
    expect(onSuggestion).toHaveBeenCalledWith({ pageId: 'page-1', summary: '요약', moves: [] })

    vi.stubGlobal('fetch', vi.fn(async () => sse(body)))
    await expect(
      streamChat(2, 3, '질문', 'request-2', {
        signal: new AbortController().signal,
        onDelta: vi.fn(),
        onDone: vi.fn(),
      }),
    ).resolves.toBeUndefined()
  })

  it('근거 문서 이벤트는 형식이 맞는 항목만, https 링크만 넘긴다', async () => {
    const items = [
      { docId: '05_bibo', title: '비보', section: '비보란', url: 'https://encykorea.aks.ac.kr/a' },
      { docId: '11_policy', title: '원칙', section: '형식', url: 'javascript:alert(1)' },
      { docId: '', title: '빈 문서', section: 'x' },
      'text',
    ]
    const body =
      `event: sources\ndata: ${JSON.stringify({ items })}\n\n` +
      'event: done\ndata: {"conversationId":3,"messageId":9,"inputTokens":4,"outputTokens":2}\n\n'
    vi.stubGlobal('fetch', vi.fn(async () => sse(body)))
    const onSources = vi.fn()

    await streamChat(2, 3, '질문', 'request-1', {
      signal: new AbortController().signal,
      onDelta: vi.fn(),
      onDone: vi.fn(),
      onSources,
    })

    expect(onSources).toHaveBeenCalledWith([
      { docId: '05_bibo', title: '비보', section: '비보란', url: 'https://encykorea.aks.ac.kr/a' },
      { docId: '11_policy', title: '원칙', section: '형식' },
    ])
  })

  it('401이면 토큰을 한 번 갱신하고 스트림 요청을 재시도한다', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(sse('', 401))
      .mockResolvedValueOnce(sse('event: done\ndata: {"messageId":9}\n\n'))
    vi.stubGlobal('fetch', fetchMock)

    await streamChat(2, 3, '질문', 'request-1', {
      signal: new AbortController().signal,
      onDelta: vi.fn(),
      onDone: vi.fn(),
    })

    expect(ensureAccessToken).toHaveBeenNthCalledWith(1, false)
    expect(ensureAccessToken).toHaveBeenNthCalledWith(2, true)
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('SSE 오류 이벤트를 화면이 처리할 API 오류로 바꾼다', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () =>
        sse('event: error\ndata: {"code":"AI_429","message":"잠시 뒤 시도해 주세요."}\n\n'),
      ),
    )

    await expect(
      streamChat(2, 3, '질문', 'request-1', {
        signal: new AbortController().signal,
        onDelta: vi.fn(),
        onDone: vi.fn(),
      }),
    ).rejects.toEqual(expect.objectContaining({ code: 'AI_429' }))
  })
})

describe('streamGeneralChat', () => {
  it('프로젝트 없이 최근 대화 10개와 함께 일반 상담 스트림을 연다', async () => {
    const fetchMock = vi.fn(
      async (_url: string, _init?: RequestInit) =>
        sse('event: message\ndata: {"delta":"네"}\n\nevent: done\ndata: {"inputTokens":3,"outputTokens":1}\n\n'),
    )
    vi.stubGlobal('fetch', fetchMock)
    const onDelta = vi.fn()
    const history = Array.from({ length: 12 }, (_, index) => ({
      role: index % 2 === 0 ? ('USER' as const) : ('ASSISTANT' as const),
      content: `대화 ${index}`,
    }))

    await streamGeneralChat('현관 거울은?', history, {
      signal: new AbortController().signal,
      onDelta,
      onDone: vi.fn(),
    })

    const [url, init] = fetchMock.mock.calls[0]!
    expect(url).toBe('/api/ai/general/messages:stream')
    const body = JSON.parse(String(init?.body)) as { content: string; history: { content: string }[] }
    expect(body.content).toBe('현관 거울은?')
    expect(body.history).toHaveLength(10)
    expect(body.history[0]!.content).toBe('대화 2')
    expect(onDelta).toHaveBeenCalledWith({ delta: '네' })
  })
})
