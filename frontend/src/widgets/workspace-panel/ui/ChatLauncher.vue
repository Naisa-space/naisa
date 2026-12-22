<script setup lang="ts">
import { X } from '@lucide/vue'
import characterWave from '@naisa/ui/assets/character-wave.webp'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import ChatPanel from './ChatPanel.vue'
import ChatTabs, { type ChatTab } from './ChatTabs.vue'
import GeneralChatPanel from './GeneralChatPanel.vue'

/**
 * 화면 오른쪽 아래에 떠 있는 챗봇. 버튼을 누르면 대화 창이 열린다.
 * 창 위의 탭으로 일반 상담과 프로젝트 상담을 오간다. 프로젝트 탭은 워크스페이스에서만(projectId를 받았을 때) 쓸 수 있다.
 */
const { projectId, offsetClass = '' } = defineProps<{
  /** 워크스페이스에서 연 프로젝트. null이면 공유 전 워크스페이스, 주지 않으면 워크스페이스 밖이다. */
  projectId?: number | null
  /** 오른쪽 패널을 피하려고 버튼·창을 옮기는 클래스 */
  offsetClass?: string
}>()

const inWorkspace = computed(() => projectId !== undefined)
const open = ref(false)
/** 처음 열 때 대화 창을 만들고, 닫아도 대화를 유지하려고 지우지 않는다. */
const mounted = ref(false)
/** 워크스페이스에서는 프로젝트 탭으로 시작한다. */
const tab = ref<ChatTab>(inWorkspace.value ? 'project' : 'general')

watch(open, (value) => {
  if (value) mounted.value = true
})
watch(inWorkspace, (inside) => {
  if (!inside) tab.value = 'general'
})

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
    class="fixed right-6 bottom-26 z-40 flex h-[min(680px,calc(100dvh-8rem))] w-[min(420px,calc(100vw-2rem))] flex-col overflow-hidden rounded-2xl border border-gray200 bg-white shadow-[0_12px_40px_rgb(0_0_0/0.16)] max-sm:right-4"
    :class="offsetClass"
  >
    <!-- 두 탭의 대화를 모두 유지하려고 숨기기만 한다. -->
    <GeneralChatPanel
      v-show="tab === 'general'"
      id="naisa-chat-panel-general"
      role="tabpanel"
      aria-labelledby="naisa-chat-tab-general"
      closable
      class="min-h-0 flex-1"
      @close="open = false"
    >
      <template #tabs>
        <ChatTabs
          :active="tab"
          :project-enabled="inWorkspace"
          :ids="tab === 'general'"
          @select="tab = $event"
        />
      </template>
    </GeneralChatPanel>
    <ChatPanel
      v-if="inWorkspace"
      v-show="tab === 'project'"
      id="naisa-chat-panel-project"
      role="tabpanel"
      aria-labelledby="naisa-chat-tab-project"
      :project-id="projectId ?? null"
      closable
      class="min-h-0 flex-1"
      @close="open = false"
    >
      <template #tabs>
        <ChatTabs :active="tab" project-enabled :ids="tab === 'project'" @select="tab = $event" />
      </template>
    </ChatPanel>
  </div>
  <!-- 버튼 자체가 말풍선 모양이다(오른쪽 아래 모서리만 덜 둥근 꼬리). -->
  <button
    type="button"
    class="fixed right-6 bottom-6 z-40 flex size-16 items-center justify-center rounded-[32px_32px_8px_32px] bg-evergreen text-white shadow-[0_8px_24px_rgb(0_0_0/0.2)] transition-transform hover:scale-105 motion-reduce:transition-none max-sm:right-4 max-sm:bottom-4"
    :class="offsetClass"
    :aria-expanded="open"
    aria-controls="naisa-chat-window"
    :aria-label="open ? '남이사 챗봇 닫기' : '남이사 챗봇 열기'"
    @click="open = !open"
  >
    <X v-if="open" class="size-6" aria-hidden="true" />
    <img v-else :src="characterWave" alt="" class="size-12 object-contain" />
  </button>
</template>
