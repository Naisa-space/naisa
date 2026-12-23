<script setup lang="ts">
import { LoaderCircle, Plus, RotateCw, Send, X } from '@lucide/vue'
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
import { FengshuiBox } from '@/shared/ui'

import { createChatTaskGate, type ChatTask } from '../model/chatTask'
import ChatMarkdown from './ChatMarkdown.vue'
import ChatSources from './ChatSources.vue'
import ChatSuggestions, { type ChatSuggestionItem } from './ChatSuggestions.vue'
import PanelFrame from './PanelFrame.vue'

const { projectId, closable = false } = defineProps<{
  projectId: number | null
  /** 떠 있는 창에서 열면 머리에 닫기 버튼을 둔다. */
  closable?: boolean
}>()
const emit = defineEmits<{ close: [] }>()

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
  if (!item) return
  // 미리보기는 같은 프로젝트의 편집 화면에서만 열 수 있다(메인 화면의 떠 있는 챗봇 등).
  item.error =
    editor.shared?.id === projectId
      ? editor.showSuggestion(item.value)
      : '이 프로젝트의 워크스페이스를 열면 미리 볼 수 있어요.'
}
/** 미리보기 전에 요약만 읽는다. 형식 검사는 미리보기를 열 때 편집 화면이 한다. */
/** 허용을 누르면 추천을 새 페이지(추천안)로 만든다. 원래 페이지는 그대로 두고, 실행 취소로 되돌릴 수 있다. */
function createPage(message: DisplayMessage, index: number) {
  const item = message.suggestions?.[index]
  if (!item || item.created) return
  if (editor.shared?.id !== projectId) {
    item.error = '이 프로젝트의 워크스페이스를 열면 페이지를 만들 수 있어요.'
    return
  }
  const error = editor.showSuggestion(item.value) ?? editor.saveSuggestionAsPage()
  if (error) {
    // 미리보기는 열렸는데 저장하지 못했으면(페이지 한도 등) 미리보기를 닫지 않고 이유를 보여 준다.
    item.error = error
    return
  }
  item.error = undefined
  item.created = true
}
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
/**
 * 첫 화면의 AI 배치 버튼. 누르면 prompt를 질문으로 보낸다.
 * 서버 프롬프트(InteriorSystemPrompt)가 두 이름을 보고 기존 가구만 옮길지, 새 가구까지 놓을지 정한다.
 */
const actions = [
  {
    label: '가구 배치 추천',
    description: '기존에 넣으신 가구들로만 배치 조합을 해 줘요.',
    prompt: '가구 배치 추천: 지금 페이지에 있는 가구만 써서 더 나은 배치 조합을 추천해 줘. 새 가구는 넣지 마.',
  },
  {
    label: '남이사 대신 도와주기',
    description: '창문과 문 열리는 방향을 보고 필요한 가구까지 남이사가 알아서 골라 놓아요.',
    prompt:
      '남이사 대신 도와주기: 방 크기와 창문·문 위치, 문이 열리는 방향을 고려해서 필요한 가구를 직접 골라 넣고 배치까지 해 줘.',
  },
]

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
      <div class="flex shrink-0 items-center gap-1">
      <UiButton
        size="sm"
        variant="outline"
        :disabled="!projectId || busy"
        @click="startConversation"
      >
        <Plus class="size-4" aria-hidden="true" /> 새 대화
      </UiButton>
      <UiButton
        v-if="closable"
        size="sm"
        variant="ghost"
        class="px-2!"
        aria-label="챗봇 창 닫기"
        @click="emit('close')"
      >
        <X class="size-4" aria-hidden="true" />
      </UiButton>
      </div>
    </template>
    <template v-if="$slots.tabs" #tabs><slot name="tabs" /></template>

    <div v-if="projectId && conversations.length" class="mb-4">
      <label for="chat-history" class="mb-1 block text-gray700-caption">대화 내역</label>
      <!-- 흰 창 위에서 잘 보이게 기본 선택 상자보다 진한 회색을 입힌다. -->
      <UiSelect
        id="chat-history"
        class="w-full border border-gray300 bg-gray200!"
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

    <div ref="messageList" class="min-h-0 space-y-5" role="log" aria-live="polite">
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
      <div v-else-if="messages.length === 0" class="flex flex-col items-center pt-4 text-center">
        <!-- 프로젝트 탭의 남이사는 풍수 선생 차림이다. -->
        <FengshuiBox :size="120" />
        <p class="mt-3 text-black-h3">풍수 선생 남이사예요</p>
        <p class="mt-1 text-gray700-sub">
          이 프로젝트의 공간 치수, 가구 배치, 풍수 문서, MIBT 취향을 보고 함께 고민해 드릴게요.
        </p>
        <!-- 첫 질문을 보내면 대화가 생기면서 사라진다. -->
        <ul class="mt-6 flex w-full flex-col gap-3" aria-label="AI 가구 배치">
          <li v-for="action in actions" :key="action.label">
            <button
              type="button"
              class="w-full rounded-xl border-2 border-blue700 bg-white px-4 py-3 text-left transition-colors hover:bg-blue50 disabled:opacity-50"
              :disabled="busy"
              @click="send(action.prompt)"
            >
              <span class="block text-base font-bold text-blue700">{{ action.label }}</span>
              <span class="mt-0.5 block text-xs text-gray700">{{ action.description }}</span>
            </button>
          </li>
        </ul>
      </div>
      <template v-else>
        <article
          v-for="message in messages"
          :key="message.id"
          class="flex gap-2"
          :class="message.role === 'USER' ? 'justify-end' : 'justify-start'"
          :aria-label="message.role === 'USER' ? '내 질문' : '남이사 답변'"
        >
          <span
            v-if="message.role !== 'USER'"
            class="mt-0.5 flex size-8 shrink-0 items-center justify-center overflow-hidden rounded-full bg-green50"
            aria-hidden="true"
          >
            <FengshuiBox :size="28" />
          </span>
          <div
            class="min-w-0 max-w-[85%] whitespace-pre-wrap break-words text-sm leading-relaxed"
            :class="
              message.role === 'USER'
                ? 'rounded-2xl rounded-br-md bg-evergreen px-4 py-2.5 text-white'
                : 'flex-1'
            "
          >
            <p v-if="message.role !== 'USER'" class="mb-1 text-xs font-semibold text-gray700">
              풍수 선생 남이사
            </p>
            <div
              v-if="message.role !== 'USER'"
              class="rounded-2xl rounded-tl-md bg-gray100 px-4 py-2.5 text-black"
            >
              <span
                v-if="message.pending && !message.content"
                class="inline-flex items-center gap-2 text-gray700-sub"
                role="status"
              >
                <span class="flex gap-1" aria-hidden="true">
                  <span
                    v-for="dot in 3"
                    :key="dot"
                    class="size-1.5 animate-bounce rounded-full bg-gray400 motion-reduce:animate-none"
                    :style="{ animationDelay: `${(dot - 1) * 150}ms` }"
                  />
                </span>
                공간을 살펴보고 있어요…
              </span>
              <ChatMarkdown v-else :content="message.content" />
            </div>
            <template v-else>{{ message.content }}</template>
            <ChatSources
              v-if="message.sources?.length && !message.pending"
              :sources="message.sources"
            />
            <ChatSuggestions
              v-if="message.suggestions?.length && !message.pending"
              :suggestions="message.suggestions"
              :can-create="!editor.isViewer && !editor.locked"
              @preview="(index) => preview(message, index)"
              @create="(index) => createPage(message, index)"
            />
          </div>
        </article>
      </template>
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
      <form
        class="flex items-end gap-2 rounded-2xl border border-gray300 bg-white py-2 pr-2 pl-4 transition-shadow focus-within:border-evergreen focus-within:shadow-[0_0_0_1px_var(--color-evergreen)]"
        @submit.prevent="send()"
      >
        <textarea
          v-model="draft"
          class="max-h-40 min-h-9 flex-1 resize-none bg-transparent py-1.5 text-sm outline-none field-sizing-content placeholder:text-gray400 focus-visible:outline-none disabled:cursor-not-allowed"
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
          size="sm"
          class="size-9! shrink-0 rounded-full! px-0!"
          :disabled="!projectId || !draft.trim() || busy"
          aria-label="질문 보내기"
        >
          <LoaderCircle v-if="sending || creating" class="size-4 animate-spin" aria-hidden="true" />
          <Send v-else class="size-4" aria-hidden="true" />
        </UiButton>
      </form>
      <p v-if="draft.length" class="mt-2 text-right text-gray500-small">{{ draft.length }}/2000</p>
    </template>
  </PanelFrame>
</template>
