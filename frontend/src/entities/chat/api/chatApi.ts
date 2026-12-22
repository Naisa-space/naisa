import {
  apiClient,
  ApiClientError,
  createSseParser,
  ensureAccessToken,
  getAuthGeneration,
  getCsrfToken,
  getAccessTokenSubject,
  type ApiFailureResponse,
  type ApiSuccessResponse,
} from '@/shared/api'
import { env } from '@/shared/config'

import type {
  ChatConversation,
  ChatDeltaEvent,
  ChatDoneEvent,
  ChatErrorEvent,
  ChatMessage,
  ChatSource,
  PageResponse,
} from '../model/types'

const conversationsPath = (projectId: number) => `/projects/${projectId}/ai/conversations`

export async function createConversation(
  projectId: number,
  signal?: AbortSignal,
): Promise<ChatConversation> {
  const csrf = await getCsrfToken()
  const response = await apiClient.post<ApiSuccessResponse<ChatConversation>>(
    conversationsPath(projectId),
    null,
    { headers: { 'X-XSRF-TOKEN': csrf }, signal },
  )
  return response.data.data
}

export async function fetchConversations(
  projectId: number,
  signal?: AbortSignal,
): Promise<ChatConversation[]> {
  const response = await apiClient.get<ApiSuccessResponse<PageResponse<ChatConversation>>>(
    conversationsPath(projectId),
    { signal },
  )
  return response.data.data.content
}

export async function fetchMessages(
  projectId: number,
  conversationId: number,
  signal?: AbortSignal,
): Promise<ChatMessage[]> {
  const response = await apiClient.get<ApiSuccessResponse<PageResponse<ChatMessage>>>(
    `${conversationsPath(projectId)}/${conversationId}/messages`,
    { signal },
  )
  return response.data.data.content
}

async function streamResponse(
  path: string,
  body: unknown,
  signal: AbortSignal,
  forceRefresh: boolean,
): Promise<Response> {
  const previousSubject = getAccessTokenSubject()
  const previousGeneration = getAuthGeneration()
  const [token, csrf] = await Promise.all([ensureAccessToken(forceRefresh), getCsrfToken()])
  if (
    previousGeneration !== getAuthGeneration() ||
    previousSubject !== getAccessTokenSubject()
  ) {
    throw new ApiClientError('AUTH_SUBJECT_CHANGED', '로그인 사용자가 변경되었습니다.', 401)
  }
  return fetch(`${env.apiBaseUrl}${path}`, {
    method: 'POST',
    credentials: 'include',
    signal,
    headers: {
      Accept: 'text/event-stream',
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
      'X-XSRF-TOKEN': csrf,
    },
    body: JSON.stringify(body),
  })
}

async function responseError(response: Response): Promise<ApiClientError> {
  let body: ApiFailureResponse | undefined
  try {
    body = (await response.json()) as ApiFailureResponse
  } catch {
    // SSE 연결 전에 본문 없이 실패할 수 있다.
  }
  return new ApiClientError(
    body?.error?.code ?? 'NETWORK_ERROR',
    body?.error?.message ?? '남이사의 답변을 불러오지 못했어요.',
    response.status,
  )
}

/** 서버가 보낸 근거 목록을 읽는다. 링크는 https만 남긴다. */
export function readSources(value: unknown): ChatSource[] {
  const items = (value as { items?: unknown } | null)?.items
  if (!Array.isArray(items)) return []
  const text = (item: unknown, key: string) => {
    const field = (item as Record<string, unknown>)[key]
    return typeof field === 'string' ? field : undefined
  }
  return items.flatMap((item): ChatSource[] => {
    if (typeof item !== 'object' || item === null) return []
    const docId = text(item, 'docId')
    const title = text(item, 'title')
    const section = text(item, 'section')
    if (!docId || !title || !section) return []
    const url = text(item, 'url')
    return [{ docId, title, section, ...(url?.startsWith('https://') && { url }) }]
  })
}

export interface ChatStreamHandlers {
  signal: AbortSignal
  onDelta: (event: ChatDeltaEvent) => void
  onDone: (event: ChatDoneEvent) => void
  /** 배치 추천처럼 답변과 함께 온 것. 형식은 받는 쪽(편집 화면)이 검사한다. */
  onSuggestion?: (value: unknown) => void
  /** 답변의 근거 문서. 형식이 틀린 항목은 버린다. */
  onSources?: (sources: ChatSource[]) => void
}

export async function streamChat(
  projectId: number,
  conversationId: number,
  content: string,
  requestId: string,
  handlers: ChatStreamHandlers,
): Promise<void> {
  await readStream(
    `${conversationsPath(projectId)}/${conversationId}/messages:stream`,
    { requestId, content },
    handlers,
  )
}

/** 일반 상담에서 함께 보내는 이전 대화. 서버는 최근 10개만 쓴다. */
export interface GeneralChatTurn {
  role: 'USER' | 'ASSISTANT'
  content: string
}

/** 프로젝트 없이 묻는 일반 상담. 서버에 저장되지 않아 이전 대화를 함께 보낸다. */
export async function streamGeneralChat(
  content: string,
  history: GeneralChatTurn[],
  handlers: Omit<ChatStreamHandlers, 'onSuggestion'>,
): Promise<void> {
  await readStream('/ai/general/messages:stream', { content, history: history.slice(-10) }, handlers)
}

async function readStream(path: string, body: unknown, handlers: ChatStreamHandlers): Promise<void> {
  let response = await streamResponse(path, body, handlers.signal, false)
  if (response.status === 401) {
    response = await streamResponse(path, body, handlers.signal, true)
  }
  if (!response.ok) throw await responseError(response)
  if (!response.body) throw new ApiClientError('NETWORK_ERROR', '스트리밍 응답이 비어 있어요.')

  let streamError: ChatErrorEvent | undefined
  let completed = false
  const parser = createSseParser(({ event, data }) => {
    const value: unknown = JSON.parse(data)
    if (event === 'message') handlers.onDelta(value as ChatDeltaEvent)
    else if (event === 'done') {
      completed = true
      handlers.onDone(value as ChatDoneEvent)
    }
    else if (event === 'error') streamError = value as ChatErrorEvent
    else if (event === 'suggestion') handlers.onSuggestion?.(value)
    else if (event === 'sources') handlers.onSources?.(readSources(value))
  })
  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    parser.push(decoder.decode(value, { stream: true }))
  }
  parser.push(decoder.decode())
  parser.finish()
  if (streamError) throw new ApiClientError(streamError.code, streamError.message)
  if (!completed) throw new ApiClientError('NETWORK_ERROR', '답변 연결이 예기치 않게 종료됐어요.')
}
