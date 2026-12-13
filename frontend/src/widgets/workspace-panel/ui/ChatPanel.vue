<script setup lang="ts">
import { LoaderCircle, Plus, RotateCw, Send } from '@lucide/vue'
import { UiButton, UiEmptyState } from '@naisa/ui'
import characterWave from '@naisa/ui/assets/character-wave.webp'
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'

import {
  createConversation,
  fetchConversations,
  fetchMessages,
  streamChat,
  type ChatConversation,
  type ChatMessage,
} from '@/entities/chat'
import { ApiClientError } from '@/shared/api'

import PanelFrame from './PanelFrame.vue'

const { projectId } = defineProps<{ projectId: number | null }>()

interface DisplayMessage extends ChatMessage {
  pending?: boolean
}

const conversations = ref<ChatConversation[]>([])
const activeId = ref<number>()
const messages = ref<DisplayMessage[]>([])
const draft = ref('')
const loading = ref(false)
const sending = ref(false)
const error = ref('')
const retryContent = ref('')
const messageList = ref<HTMLElement>()
let request: AbortController | undefined
let visit = 0
let temporaryId = 0

function errorMessage(value: unknown) {
  if (value instanceof ApiClientError) {
    if (value.status === 429 || value.code === 'AI_429')
      return '질문이 잠시 많아요. 잠깐 뒤 다시 보내 주세요.'
    if (value.status === 401) return '로그인이 만료됐어요. 다시 로그인한 뒤 이용해 주세요.'
    return value.message
  }
  return '남이사와 연결하지 못했어요. 잠시 뒤 다시 시도해 주세요.'
}

async function scrollToLatest() {
  await nextTick()
  messageList.value?.lastElementChild?.scrollIntoView({ block: 'end', behavior: 'smooth' })
}

async function loadMessages(conversationId: number, current = visit) {
  if (!projectId) return
  loading.value = true
  error.value = ''
  try {
    const result = await fetchMessages(projectId, conversationId)
    if (current !== visit || activeId.value !== conversationId) return
    messages.value = result
    await scrollToLatest()
  } catch (value) {
    if (current === visit) error.value = errorMessage(value)
  } finally {
    if (current === visit) loading.value = false
  }
}

async function openConversation(conversationId: number) {
  request?.abort()
  sending.value = false
  activeId.value = conversationId
  messages.value = []
  await loadMessages(conversationId)
}

async function load() {
  const current = ++visit
  request?.abort()
  conversations.value = []
  activeId.value = undefined
  messages.value = []
  error.value = ''
  retryContent.value = ''
  if (!projectId) return
  loading.value = true
  try {
    const result = await fetchConversations(projectId)
    if (current !== visit) return
    conversations.value = result
    const first = result[0]
    if (first) {
      activeId.value = first.id
      await loadMessages(first.id, current)
    }
  } catch (value) {
    if (current === visit) error.value = errorMessage(value)
  } finally {
    if (current === visit) loading.value = false
  }
}

async function startConversation() {
  if (!projectId || sending.value) return
  request?.abort()
  error.value = ''
  try {
    const conversation = await createConversation(projectId)
    conversations.value.unshift(conversation)
    activeId.value = conversation.id
    messages.value = []
  } catch (value) {
    error.value = errorMessage(value)
  }
}

async function send(content = draft.value) {
  const question = content.trim()
  if (!projectId || !question || sending.value) return
  error.value = ''
  retryContent.value = ''
  let conversationId = activeId.value
  try {
    if (!conversationId) {
      const conversation = await createConversation(projectId)
      conversations.value.unshift(conversation)
      activeId.value = conversation.id
      conversationId = conversation.id
    }
    draft.value = ''
    const createdAt = new Date().toISOString()
    const userMessage: DisplayMessage = {
      id: --temporaryId,
      role: 'USER',
      status: 'COMPLETED',
      content: question,
      inputTokens: null,
      outputTokens: null,
      createdAt,
    }
    const assistantMessage: DisplayMessage = {
      ...userMessage,
      id: --temporaryId,
      role: 'ASSISTANT',
      content: '',
      pending: true,
    }
    messages.value.push(userMessage, assistantMessage)
    sending.value = true
    await scrollToLatest()
    request = new AbortController()
    await streamChat(projectId, conversationId, question, {
      signal: request.signal,
      onDelta: ({ delta }) => {
        assistantMessage.content += delta
        void scrollToLatest()
      },
      onDone: ({ messageId, inputTokens, outputTokens }) => {
        assistantMessage.id = messageId
        assistantMessage.inputTokens = inputTokens
        assistantMessage.outputTokens = outputTokens
        assistantMessage.pending = false
      },
    })
    try {
      conversations.value = await fetchConversations(projectId)
    } catch {
      // 답변은 완료됐으므로 대화 제목 새로고침 실패를 전송 실패로 보이지 않는다.
    }
  } catch (value) {
    if (value instanceof DOMException && value.name === 'AbortError') return
    error.value = errorMessage(value)
    retryContent.value = question
    if (conversationId) await loadMessages(conversationId)
  } finally {
    sending.value = false
    request = undefined
  }
}

watch(() => projectId, load, { immediate: true })
onBeforeUnmount(() => {
  visit++
  request?.abort()
})
</script>

<template>
  <PanelFrame title="남이사 챗봇">
    <template #header>
      <UiButton
        size="sm"
        variant="outline"
        :disabled="!projectId || sending"
        @click="startConversation"
      >
        <Plus class="size-4" aria-hidden="true" /> 새 대화
      </UiButton>
    </template>

    <div v-if="projectId && conversations.length" class="mb-4">
      <label for="chat-history" class="mb-1 block text-gray700-caption">대화 내역</label>
      <select
        id="chat-history"
        class="input-white-base w-full"
        :value="activeId"
        :disabled="sending"
        @change="openConversation(Number(($event.target as HTMLSelectElement).value))"
      >
        <option v-for="conversation in conversations" :key="conversation.id" :value="conversation.id">
          {{ conversation.title }}
        </option>
      </select>
    </div>

    <div ref="messageList" class="min-h-0 space-y-3" role="log" aria-live="polite">
      <p
        v-if="loading"
        role="status"
        class="flex items-center justify-center gap-2 py-8 text-gray700-sub"
      >
        <LoaderCircle class="size-4 animate-spin" aria-hidden="true" /> 대화를 불러오는 중…
      </p>
      <UiEmptyState
        v-else-if="!projectId"
        class="pt-10"
        :image="characterWave"
        :image-height="112"
        title="공유 워크스페이스에서 만나요"
        description="프로젝트를 함께 작업으로 옮기면 남이사에게 질문할 수 있어요."
      />
      <UiEmptyState
        v-else-if="messages.length === 0"
        class="pt-8"
        :image="characterWave"
        :image-height="112"
        title="안녕하세요, 남이사예요"
        description="공간 치수, 가구 배치, MIBT 취향을 바탕으로 함께 고민해 드릴게요."
      />
      <article
        v-for="message in messages"
        v-else
        :key="message.id"
        class="max-w-[88%] whitespace-pre-wrap break-words rounded-xl px-3 py-2 text-sm"
        :class="
          message.role === 'USER'
            ? 'ml-auto bg-evergreen600 text-white'
            : 'mr-auto bg-gray100 text-gray900'
        "
      >
        <span
          v-if="message.pending && !message.content"
          class="inline-flex items-center gap-2 text-gray700-sub"
        >
          <LoaderCircle class="size-4 animate-spin" aria-hidden="true" /> 공간을 살펴보고 있어요…
        </span>
        <template v-else>{{ message.content }}</template>
      </article>
    </div>

    <div v-if="error" class="mt-4 rounded-lg bg-red50 p-3 text-red700-caption" role="alert">
      <p>{{ error }}</p>
      <button
        v-if="retryContent"
        type="button"
        class="mt-2 inline-flex items-center gap-1 font-semibold underline"
        :disabled="sending"
        @click="send(retryContent)"
      >
        <RotateCw class="size-3.5" aria-hidden="true" /> 다시 보내기
      </button>
    </div>

    <template #footer>
      <form class="flex items-end gap-2" @submit.prevent="send()">
        <textarea
          v-model="draft"
          class="input-white-base min-h-10 flex-1 resize-none"
          aria-label="남이사에게 질문"
          maxlength="2000"
          rows="2"
          :disabled="!projectId || sending"
          :placeholder="
            projectId
              ? '가구 배치와 공간에 관해 물어보세요'
              : '공유 워크스페이스에서 이용할 수 있어요'
          "
          @keydown.enter.exact.prevent="send()"
        />
        <UiButton
          type="submit"
          :disabled="!projectId || !draft.trim() || sending"
          aria-label="질문 보내기"
        >
          <LoaderCircle v-if="sending" class="size-4 animate-spin" aria-hidden="true" />
          <Send v-else class="size-4" aria-hidden="true" />
        </UiButton>
      </form>
      <p class="mt-2 text-gray500-caption">
        남이사는 실수할 수 있어요. 중요한 치수는 직접 확인해 주세요.
      </p>
    </template>
  </PanelFrame>
</template>
