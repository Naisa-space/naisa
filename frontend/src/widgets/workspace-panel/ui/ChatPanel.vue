<script setup lang="ts">
import { LoaderCircle, Plus, RotateCw, Send } from '@lucide/vue'
import { UiButton, UiEmptyState, UiSelect } from '@naisa/ui'
import characterWave from '@naisa/ui/assets/character-wave.webp'
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

import {
  createConversation,
  fetchConversations,
  fetchMessages,
  streamChat,
  type ChatConversation,
  type ChatMessage,
  type ChatSource,
} from '@/entities/chat'
import { useLayoutEditorStore } from '@/features/edit-layout'
import { ApiClientError } from '@/shared/api'

import { createChatTaskGate, type ChatTask } from '../model/chatTask'
import ChatSources from './ChatSources.vue'
import ChatSuggestions, { type ChatSuggestionItem } from './ChatSuggestions.vue'
import PanelFrame from './PanelFrame.vue'

const { projectId } = defineProps<{ projectId: number | null }>()

interface DisplayMessage extends ChatMessage {
  pending?: boolean
  /** 답변과 함께 온 배치 추천. 한 답변에 여러 개 올 수 있고, 대화를 다시 불러오면 남지 않는다. */
  suggestions?: (ChatSuggestionItem & { value: unknown })[]
  /** 답변의 근거 문서. 대화를 다시 불러오면 없다. */
  sources?: ChatSource[]
}

const editor = useLayoutEditorStore()

function preview(message: DisplayMessage, index: number) {
  const item = message.suggestions?.[index]
  if (item) item.error = editor.showSuggestion(item.value)
}
/** 미리보기 전에 요약만 읽는다. 형식 검사는 미리보기를 열 때 편집 화면이 한다. */
function summaryOf(value: unknown) {
  const summary = (value as { summary?: unknown } | null)?.summary
  return typeof summary === 'string' ? summary : ''
}

const conversations = ref<ChatConversation[]>([])
const activeId = ref<number>()
const messages = ref<DisplayMessage[]>([])
const draft = ref('')
const loading = ref(false)
const sending = ref(false)
const creating = ref(false)
const loadError = ref('')
const sendError = ref('')
const retryContent = ref('')
const retryRequestId = ref('')
const messageList = ref<HTMLElement>()
let temporaryId = 0
const loadGate = createChatTaskGate()
const actionGate = createChatTaskGate()
const busy = computed(() => loading.value || sending.value || creating.value)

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

function current(task: ChatTask) {
  return actionGate.current(task) && projectId === task.projectId
}

async function loadMessages(conversationId: number, task: ChatTask) {
  try {
    const result = await fetchMessages(task.projectId, conversationId, task.controller.signal)
    if (
      !loadGate.current(task) ||
      projectId !== task.projectId ||
      activeId.value !== conversationId
    )
      return
    messages.value = result
    await scrollToLatest()
  } catch (value) {
    if (loadGate.current(task) && !(value instanceof DOMException && value.name === 'AbortError'))
      loadError.value = errorMessage(value)
  } finally {
    if (loadGate.finish(task)) loading.value = false
  }
}

async function openConversation(conversationId: number) {
  if (!projectId || busy.value) return
  loadGate.cancel()
  const task = loadGate.begin(projectId)
  if (!task) return
  loading.value = true
  loadError.value = ''
  activeId.value = conversationId
  messages.value = []
  await loadMessages(conversationId, task)
}

async function load() {
  actionGate.cancel()
  loadGate.cancel()
  sending.value = false
  creating.value = false
  loading.value = false
  conversations.value = []
  activeId.value = undefined
  messages.value = []
  loadError.value = ''
  sendError.value = ''
  retryContent.value = ''
  retryRequestId.value = ''
  if (!projectId) return
  const task = loadGate.begin(projectId)
  if (!task) return
  loading.value = true
  try {
    const result = await fetchConversations(task.projectId, task.controller.signal)
    if (!loadGate.current(task) || projectId !== task.projectId) return
    conversations.value = result
    const first = result[0]
    if (first) {
      activeId.value = first.id
      const messageResult = await fetchMessages(task.projectId, first.id, task.controller.signal)
      if (!loadGate.current(task) || projectId !== task.projectId || activeId.value !== first.id)
        return
      messages.value = messageResult
      await scrollToLatest()
    }
  } catch (value) {
    if (loadGate.current(task) && !(value instanceof DOMException && value.name === 'AbortError'))
      loadError.value = errorMessage(value)
  } finally {
    if (loadGate.finish(task)) loading.value = false
  }
}

async function startConversation() {
  if (!projectId || busy.value) return
  const task = actionGate.begin(projectId)
  if (!task) return
  creating.value = true
  sendError.value = ''
  try {
    const conversation = await createConversation(task.projectId, task.controller.signal)
    if (!current(task)) return
    conversations.value.unshift(conversation)
    activeId.value = conversation.id
    messages.value = []
  } catch (value) {
    if (current(task) && !(value instanceof DOMException && value.name === 'AbortError'))
      sendError.value = errorMessage(value)
  } finally {
    if (actionGate.finish(task)) creating.value = false
  }
}

async function send(content: string = draft.value, requestId: string = crypto.randomUUID()) {
  const question = content.trim()
  if (!projectId || !question || busy.value) return
  const task = actionGate.begin(projectId)
  if (!task) return
  sending.value = true
  sendError.value = ''
  retryContent.value = ''
  retryRequestId.value = ''
  let conversationId = activeId.value
  try {
    if (!conversationId) {
      const conversation = await createConversation(task.projectId, task.controller.signal)
      if (!current(task)) return
      conversations.value.unshift(conversation)
      activeId.value = conversation.id
      conversationId = conversation.id
    }
    if (!current(task) || activeId.value !== conversationId) return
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
    const assistantId = assistantMessage.id
    messages.value.push(userMessage, assistantMessage)
    await scrollToLatest()
    if (!current(task)) return
    await streamChat(task.projectId, conversationId, question, requestId, {
      signal: task.controller.signal,
      onDelta: ({ delta }) => {
        if (!current(task)) return
        const assistant = messages.value.find(({ id }) => id === assistantId)
        if (!assistant) return
        assistant.content += delta
        void scrollToLatest()
      },
      onSuggestion: (value) => {
        if (!current(task)) return
        const assistant = messages.value.find(({ id }) => id === assistantId)
        if (assistant) (assistant.suggestions ??= []).push({ value, summary: summaryOf(value) })
      },
      onSources: (sources) => {
        if (!current(task) || !sources.length) return
        const assistant = messages.value.find(({ id }) => id === assistantId)
        if (assistant) assistant.sources = [...(assistant.sources ?? []), ...sources]
      },
      onDone: ({ messageId, inputTokens, outputTokens }) => {
        if (!current(task)) return
        const assistant = messages.value.find(({ id }) => id === assistantId)
        if (!assistant) return
        assistant.id = messageId
        assistant.inputTokens = inputTokens
        assistant.outputTokens = outputTokens
        assistant.pending = false
      },
    })
    if (!current(task)) return
    try {
      const result = await fetchConversations(task.projectId, task.controller.signal)
      if (current(task)) conversations.value = result
    } catch {
      // 답변은 완료됐으므로 대화 제목 새로고침 실패를 전송 실패로 보이지 않는다.
    }
  } catch (value) {
    if (!current(task) || (value instanceof DOMException && value.name === 'AbortError')) return
    sendError.value = errorMessage(value)
    retryContent.value = question
    retryRequestId.value = requestId
    if (conversationId) {
      try {
        const result = await fetchMessages(task.projectId, conversationId, task.controller.signal)
        if (current(task) && activeId.value === conversationId) messages.value = result
      } catch (loadFailure) {
        if (current(task)) loadError.value = errorMessage(loadFailure)
      }
    }
  } finally {
    if (actionGate.finish(task)) sending.value = false
  }
}

watch(() => projectId, load, { immediate: true })
onBeforeUnmount(() => {
  actionGate.cancel()
  loadGate.cancel()
})
</script>

<template>
  <PanelFrame title="남이사 챗봇">
    <template #header>
      <UiButton
        size="sm"
        variant="outline"
        :disabled="!projectId || busy"
        @click="startConversation"
      >
        <Plus class="size-4" aria-hidden="true" /> 새 대화
      </UiButton>
    </template>

    <div v-if="projectId && conversations.length" class="mb-4">
      <label for="chat-history" class="mb-1 block text-gray700-caption">대화 내역</label>
      <UiSelect
        id="chat-history"
        class="w-full"
        :model-value="activeId"
        :disabled="busy"
        :options="
          conversations.map((conversation) => ({
            value: conversation.id,
            label: conversation.title,
          }))
        "
        @update:model-value="openConversation"
      />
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
      <div v-else-if="messages.length === 0" class="flex flex-col items-center pt-8">
        <UiEmptyState
          :image="characterWave"
          :image-height="112"
          title="안녕하세요, 남이사예요"
          description="공간 치수, 가구 배치, MIBT 취향을 바탕으로 함께 고민해 드릴게요."
        />
        <!-- 첫 질문을 보내면 대화가 생기면서 사라진다. -->
        <p class="mt-4 max-w-[88%] rounded-xl bg-gray100 px-4 py-3 text-center text-sm text-gray700">
          남이사는 실수할 수 있어요.<br />중요한 치수는 직접 확인해 주세요.
        </p>
      </div>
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
        <ChatSources v-if="message.sources?.length && !message.pending" :sources="message.sources" />
        <ChatSuggestions
          v-if="message.suggestions?.length && !message.pending"
          :suggestions="message.suggestions"
          @preview="(index) => preview(message, index)"
        />
      </article>
    </div>

    <div
      v-if="loadError || sendError"
      class="mt-4 rounded-lg bg-red50 p-3 text-red700-caption"
      role="alert"
    >
      <p v-if="sendError">{{ sendError }}</p>
      <p v-if="loadError">{{ loadError }}</p>
      <button
        v-if="retryContent"
        type="button"
        class="mt-2 inline-flex items-center gap-1 font-semibold underline"
        :disabled="busy"
        @click="send(retryContent, retryRequestId)"
      >
        <RotateCw class="size-3.5" aria-hidden="true" /> 다시 보내기
      </button>
    </div>

    <template #footer>
      <form class="flex items-end gap-2" @submit.prevent="send()">
        <textarea
          v-model="draft"
          class="input-white-base max-h-40 flex-1 resize-none field-sizing-content"
          aria-label="남이사에게 질문"
          maxlength="2000"
          rows="1"
          :disabled="!projectId || busy"
          :placeholder="
            projectId
              ? '가구 배치와 공간에 관해 물어보세요'
              : '공유 워크스페이스에서 이용할 수 있어요'
          "
          @keydown.enter.exact.prevent="send()"
        />
        <UiButton
          type="submit"
          class="h-[46px] shrink-0"
          :disabled="!projectId || !draft.trim() || busy"
          aria-label="질문 보내기"
        >
          <LoaderCircle v-if="sending || creating" class="size-4 animate-spin" aria-hidden="true" />
          <Send v-else class="size-4" aria-hidden="true" />
        </UiButton>
      </form>
    </template>
  </PanelFrame>
</template>
