export type ChatRole = 'USER' | 'ASSISTANT'
export type ChatMessageStatus = 'PROCESSING' | 'COMPLETED' | 'FAILED'

export interface ChatConversation {
  id: number
  projectId: number
  title: string
  createdAt: string
  updatedAt: string
}

export interface ChatMessage {
  id: number
  role: ChatRole
  status: ChatMessageStatus
  content: string
  inputTokens: number | null
  outputTokens: number | null
  createdAt: string
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface ChatDeltaEvent {
  conversationId: number
  delta: string
}

export interface ChatDoneEvent {
  conversationId: number
  messageId: number
  inputTokens: number
  outputTokens: number
  requestId?: string
}

export interface ChatErrorEvent {
  code: string
  message: string
}

/** 답변의 근거로 찾은 지식 문서 조각. 본문은 모델만 받고 화면에는 제목과 출처만 온다. */
export interface ChatSource {
  docId: string
  title: string
  section: string
  url?: string
}
