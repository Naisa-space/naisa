<script setup lang="ts">
import { MessageCircle, X } from '@lucide/vue'
import { UiSelect } from '@naisa/ui'
import characterWave from '@naisa/ui/assets/character-wave.webp'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import { useProjectStore } from '@/entities/project'

import ChatPanel from './ChatPanel.vue'

/**
 * 화면 오른쪽 아래에 떠 있는 챗봇. 버튼을 누르면 대화 창이 열린다.
 * 워크스페이스에서는 지금 연 프로젝트로 묻고(projectId), 그 밖의 화면에서는 내 프로젝트를 골라 묻는다.
 */
const { projectId, offsetClass = '' } = defineProps<{
  /** 정해진 프로젝트. null이면 공유 전 워크스페이스, 주지 않으면 프로젝트를 고른다. */
  projectId?: number | null
  /** 오른쪽 패널을 피하려고 버튼·창을 옮기는 클래스 */
  offsetClass?: string
}>()

const open = ref(false)
/** 처음 열 때 대화 창을 만들고, 닫아도 대화를 유지하려고 지우지 않는다. */
const mounted = ref(false)
const projects = useProjectStore()
const picked = ref<number>()
const picking = computed(() => projectId === undefined)
const target = computed(() => (picking.value ? (picked.value ?? null) : projectId!))

watch(open, (value) => {
  if (!value) return
  mounted.value = true
  if (picking.value && projects.status === 'idle') void projects.load(0)
})
watch(
  () => projects.items,
  (items) => {
    if (picked.value === undefined || !items.some(({ id }) => id === picked.value)) picked.value = items[0]?.id
  },
  { immediate: true },
)

const closeOnEscape = (event: KeyboardEvent) => {
  if (event.key === 'Escape' && open.value) open.value = false
}
onMounted(() => window.addEventListener('keydown', closeOnEscape))
onBeforeUnmount(() => window.removeEventListener('keydown', closeOnEscape))
</script>

<template>
  <div
    v-if="mounted"
    v-show="open"
    id="naisa-chat-window"
    class="fixed right-6 bottom-24 z-40 flex h-[min(680px,calc(100dvh-8rem))] w-[min(420px,calc(100vw-2rem))] flex-col overflow-hidden rounded-2xl border border-gray200 bg-white shadow-[0_12px_40px_rgb(0_0_0/0.16)] max-sm:right-4"
    :class="offsetClass"
  >
    <ChatPanel :project-id="target" closable class="min-h-0 flex-1" @close="open = false">
      <template v-if="picking" #context>
        <div class="mb-4">
          <label for="chat-project" class="mb-1 block text-gray700-caption">프로젝트</label>
          <UiSelect
            v-if="projects.items.length"
            id="chat-project"
            class="w-full"
            :model-value="picked"
            :options="projects.items.map(({ id, name }) => ({ value: id, label: name }))"
            @update:model-value="(value) => (picked = Number(value))"
          />
          <p v-else-if="projects.status === 'loading'" class="text-gray500-small">
            프로젝트를 불러오는 중…
          </p>
          <p v-else class="text-gray500-small">
            프로젝트를 만들면 공간과 가구를 보면서 답해 드릴게요.
          </p>
        </div>
      </template>
    </ChatPanel>
  </div>
  <button
    type="button"
    class="fixed right-6 bottom-6 z-40 flex size-14 items-center justify-center overflow-hidden rounded-full bg-evergreen text-white shadow-[0_8px_24px_rgb(0_0_0/0.2)] transition-transform hover:scale-105 motion-reduce:transition-none max-sm:right-4 max-sm:bottom-4"
    :class="offsetClass"
    :aria-expanded="open"
    aria-controls="naisa-chat-window"
    :aria-label="open ? '남이사 챗봇 닫기' : '남이사 챗봇 열기'"
    @click="open = !open"
  >
    <X v-if="open" class="size-6" aria-hidden="true" />
    <template v-else>
      <img :src="characterWave" alt="" class="size-11 object-contain" />
      <MessageCircle
        class="absolute right-1.5 bottom-1.5 size-4 rounded-full bg-white p-0.5 text-evergreen"
        aria-hidden="true"
      />
    </template>
  </button>
</template>
