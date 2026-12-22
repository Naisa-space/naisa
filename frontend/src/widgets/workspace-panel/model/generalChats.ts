import type { ChatSource, GeneralChatTurn } from '@/entities/chat'

/** 일반 상담 대화 하나. 서버에 남지 않아 이 브라우저(localStorage)에 사용자별로 둔다. */
export interface GeneralConversation {
  id: string
  title: string
  messages: (GeneralChatTurn & { sources?: ChatSource[] })[]
  updatedAt: string
}

/** 남기는 대화 수와 대화마다 남기는 말 수. 오래된 것부터 버린다. */
export const MAX_CONVERSATIONS = 20
export const MAX_MESSAGES = 60
const TITLE_MAX = 30

const key = (userId: number) => `naisa:general-chat:v1:${userId}`

/** 첫 질문을 대화 이름으로 쓴다. 길면 줄인다. */
export function conversationTitle(messages: GeneralChatTurn[]): string {
  const first = messages.find(({ role }) => role === 'USER')?.content.replace(/\s+/g, ' ').trim()
  if (!first) return '새 대화'
  return first.length > TITLE_MAX ? `${first.slice(0, TITLE_MAX)}…` : first
}

function isConversation(value: unknown): value is GeneralConversation {
  const item = value as Partial<GeneralConversation> | null
  return (
    typeof item?.id === 'string' &&
    typeof item.title === 'string' &&
    typeof item.updatedAt === 'string' &&
    Array.isArray(item.messages) &&
    item.messages.every(
      (message) =>
        (message?.role === 'USER' || message?.role === 'ASSISTANT') && typeof message.content === 'string',
    )
  )
}

/** 최근에 쓴 대화부터. 형식이 틀리거나 읽지 못하면 빈 목록으로 시작한다. */
export function loadGeneralChats(userId: number): GeneralConversation[] {
  try {
    const parsed: unknown = JSON.parse(localStorage.getItem(key(userId)) ?? '[]')
    if (!Array.isArray(parsed)) return []
    return parsed
      .filter(isConversation)
      .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      .slice(0, MAX_CONVERSATIONS)
  } catch {
    return []
  }
}

/** 저장 공간이 모자라도 대화는 화면에 남으므로 실패를 알리지 않는다. */
export function saveGeneralChats(userId: number, conversations: GeneralConversation[]): void {
  const kept = conversations
    .slice(0, MAX_CONVERSATIONS)
    .map((conversation) => ({ ...conversation, messages: conversation.messages.slice(-MAX_MESSAGES) }))
  try {
    localStorage.setItem(key(userId), JSON.stringify(kept))
  } catch {
    // 저장하지 못해도 지금 화면의 대화는 그대로 쓴다.
  }
}
