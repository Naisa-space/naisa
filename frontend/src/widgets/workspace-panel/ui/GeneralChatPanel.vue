<script setup lang="ts">
import { LoaderCircle, Plus, RotateCw, Send, X } from '@lucide/vue'
import { UiButton, UiEmptyState } from '@naisa/ui'
import characterWave from '@naisa/ui/assets/character-wave.webp'
import { nextTick, onBeforeUnmount, ref } from 'vue'

import { streamGeneralChat, type ChatSource, type GeneralChatTurn } from '@/entities/chat'
import { ApiClientError } from '@/shared/api'

import ChatSources from './ChatSources.vue'
import PanelFrame from './PanelFrame.vue'

/**
 * 프로젝트 없이 묻는 일반 상담. 대화는 서버에 남지 않고 이 창에만 있다(새 대화나 새로고침이면 지워진다).
 * 질문할 때 최근 대화를 함께 보내 앞의 이야기를 이어서 답하게 한다.
 */
const { closable = false } = defineProps<{ closable?: boolean }>()
const emit = defineEmits<{ close: [] }>()

interface GeneralMessage extends GeneralChatTurn {
  id: number
  pending?: boolean
  sources?: ChatSource[]
}

/** 새 대화 첫 화면의 예시 질문. 누르면 그대로 보낸다. */
const starters = [
  '현관에 거울을 둬도 괜찮을까요?',
  '소파와 TV는 얼마나 떨어져 있어야 해요?',
  '작은 원룸을 넓어 보이게 하려면?',
  '이사 전에 어떤 치수를 재 두면 좋아요?',
]

const messages = ref<GeneralMessage[]>([])
const draft = ref('')
const sending = ref(false)
const sendError = ref('')
const retryContent = ref('')
const messageList = ref<HTMLElement>()
let nextId = 0
let controller: AbortController | undefined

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

function reset() {
  controller?.abort()
  controller = undefined
  messages.value = []
  draft.value = ''
  sending.value = false
  sendError.value = ''
  retryContent.value = ''
}

async function send(content: string = draft.value) {
  const question = content.trim()
  if (!question || sending.value) return
  // 끝난 대화만 이전 대화로 보낸다(실패해 비어 있는 답변은 뺀다).
  const history = messages.value
    .filter((message) => !message.pending && message.content.trim())
    .map(({ role, content: text }) => ({ role, content: text }))
  const current = new AbortController()
  controller = current
  sending.value = true
  sendError.value = ''
  retryContent.value = ''
  draft.value = ''
  const assistantId = ++nextId + 1
  messages.value.push(
    { id: nextId, role: 'USER', content: question },
    { id: ++nextId, role: 'ASSISTANT', content: '', pending: true },
  )
  const assistant = () => messages.value.find(({ id }) => id === assistantId)
  await scrollToLatest()
  try {
    await streamGeneralChat(question, history, {
      signal: current.signal,
      onDelta: ({ delta }) => {
        if (controller !== current) return
        const message = assistant()
        if (!message) return
        message.content += delta
        void scrollToLatest()
      },
      onSources: (sources) => {
        const message = controller === current ? assistant() : undefined
        if (message && sources.length) message.sources = [...(message.sources ?? []), ...sources]
      },
      onDone: () => {
        const message = controller === current ? assistant() : undefined
        if (message) message.pending = false
      },
    })
  } catch (value) {
    if (controller !== current || (value instanceof DOMException && value.name === 'AbortError')) return
    // 답을 받지 못한 질문과 빈 답변은 지우고, 다시 보낼 수 있게 남긴다.
    messages.value = messages.value.filter(({ id }) => id !== assistantId && id !== assistantId - 1)
    sendError.value = errorMessage(value)
    retryContent.value = question
  } finally {
    if (controller === current) {
      sending.value = false
      controller = undefined
    }
  }
}

onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <PanelFrame title="남이사 챗봇">
    <template #header>
      <div class="flex shrink-0 items-center gap-1">
        <UiButton
          size="sm"
          variant="outline"
          :disabled="!messages.length && !sendError"
          @click="reset"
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

    <div ref="messageList" class="min-h-0 space-y-5" role="log" aria-live="polite">
      <div v-if="messages.length === 0" class="flex flex-col items-center pt-6">
        <UiEmptyState
          :image="characterWave"
          :image-height="112"
          title="안녕하세요, 남이사예요"
          description="인테리어, 풍수, 이사 준비에 관해 무엇이든 물어보세요."
        />
        <ul class="mt-6 flex w-full flex-col gap-2" aria-label="예시 질문">
          <li v-for="starter in starters" :key="starter">
            <button
              type="button"
              class="w-full rounded-xl border border-gray200 bg-white px-4 py-3 text-left text-sm text-black transition-colors hover:border-evergreen hover:bg-green50 disabled:opacity-50"
              :disabled="sending"
              @click="send(starter)"
            >
              {{ starter }}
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
            <img :src="characterWave" alt="" class="size-7 object-contain" />
          </span>
          <div
            class="min-w-0 max-w-[85%] whitespace-pre-wrap break-words text-sm leading-relaxed"
            :class="
              message.role === 'USER'
                ? 'rounded-2xl rounded-br-md bg-evergreen px-4 py-2.5 text-white'
                : 'flex-1'
            "
          >
            <template v-if="message.role !== 'USER'">
              <p class="mb-1 text-xs font-semibold text-gray700">남이사</p>
              <div class="rounded-2xl rounded-tl-md bg-gray100 px-4 py-2.5 text-black">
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
                  생각하고 있어요…
                </span>
                <template v-else>{{ message.content }}</template>
              </div>
              <ChatSources
                v-if="message.sources?.length && !message.pending"
                :sources="message.sources"
              />
            </template>
            <template v-else>{{ message.content }}</template>
          </div>
        </article>
      </template>
    </div>

    <div v-if="sendError" class="mt-4 rounded-lg bg-red50 p-3 text-red700-caption" role="alert">
      <p>{{ sendError }}</p>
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
          :disabled="sending"
          placeholder="인테리어와 이사에 관해 물어보세요"
          @keydown.enter.exact.prevent="send()"
        />
        <UiButton
          type="submit"
          size="sm"
          class="size-9! shrink-0 rounded-full! px-0!"
          :disabled="!draft.trim() || sending"
          aria-label="질문 보내기"
        >
          <LoaderCircle v-if="sending" class="size-4 animate-spin" aria-hidden="true" />
          <Send v-else class="size-4" aria-hidden="true" />
        </UiButton>
      </form>
      <p v-if="draft.length" class="mt-2 text-right text-gray500-small">{{ draft.length }}/2000</p>
    </template>
  </PanelFrame>
</template>
