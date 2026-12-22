<script setup lang="ts">
import { UiTooltip } from '@naisa/ui'
import { nextTick } from 'vue'

export type ChatTab = 'general' | 'project'

/**
 * 챗봇 창 머리 아래의 밑줄형 탭(일반 / 프로젝트). 프로젝트 탭은 워크스페이스에서만 고를 수 있다.
 * 두 패널이 각각 탭을 그리므로, 보이는 패널의 탭만 id를 가진다(ids).
 */
const { active, projectEnabled, ids } = defineProps<{
  active: ChatTab
  projectEnabled: boolean
  /** 이 탭 묶음이 보이는 패널에 있으면 true. 탭 id와 패널 연결을 이 묶음에만 붙인다. */
  ids: boolean
}>()
const emit = defineEmits<{ select: [tab: ChatTab] }>()

const tabs: { value: ChatTab; label: string }[] = [
  { value: 'general', label: '일반' },
  { value: 'project', label: '프로젝트' },
]
const DISABLED_HINT = '프로젝트 관련 질문은 워크스페이스에 들어가서 이용해 주세요.'
const disabled = (tab: ChatTab) => tab === 'project' && !projectEnabled

function select(tab: ChatTab) {
  if (!disabled(tab)) emit('select', tab)
}
/** 왼쪽·오른쪽 화살표로 옮긴다. 쓸 수 없는 탭은 건너뛴다. */
async function move(event: KeyboardEvent) {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault()
  const next: ChatTab = active === 'general' ? 'project' : 'general'
  if (disabled(next)) return
  emit('select', next)
  await nextTick()
  document.getElementById(`naisa-chat-tab-${next}`)?.focus()
}
</script>

<template>
  <div class="chat-tabs" role="tablist" aria-label="챗봇 종류" @keydown="move">
    <!-- 막힌 탭도 마우스를 올리면 이유를 보이도록 disabled 대신 aria-disabled로 막는다. -->
    <component
      :is="disabled(tab.value) ? UiTooltip : 'span'"
      v-for="tab in tabs"
      :key="tab.value"
      v-bind="disabled(tab.value) ? { text: DISABLED_HINT } : {}"
      class="flex flex-1"
    >
      <button
        :id="ids ? `naisa-chat-tab-${tab.value}` : undefined"
        type="button"
        role="tab"
        class="chat-tab"
        :aria-selected="active === tab.value"
        :aria-controls="ids && active === tab.value ? `naisa-chat-panel-${tab.value}` : undefined"
        :aria-disabled="disabled(tab.value) || undefined"
        :aria-description="disabled(tab.value) ? DISABLED_HINT : undefined"
        :tabindex="active === tab.value ? 0 : -1"
        @click="select(tab.value)"
      >
        {{ tab.label }}
      </button>
    </component>
  </div>
  <p v-if="!projectEnabled" class="px-6 pb-2 text-gray500-small">
    프로젝트 탭은 워크스페이스에 들어가면 쓸 수 있어요.
  </p>
</template>

<style scoped>
/* 고른 탭은 에버그린 글자와 굵은 밑줄로 표시한다. */
.chat-tabs {
  display: flex;
  margin: 0 24px 12px;
  border-bottom: 1px solid var(--color-gray200);
}
.chat-tab {
  position: relative;
  width: 100%;
  padding: 10px 0;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-gray500);
  transition: color 0.15s ease;
}
.chat-tab::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: -1px;
  left: 0;
  height: 3px;
  border-radius: 3px 3px 0 0;
  background: transparent;
}
.chat-tab[aria-selected='true'] {
  color: var(--color-evergreen);
}
.chat-tab[aria-selected='true']::after {
  background: var(--color-evergreen);
}
.chat-tab[aria-disabled='true'] {
  cursor: not-allowed;
  color: var(--color-gray300);
}
.chat-tab:focus-visible {
  border-radius: 6px;
  outline: 2px solid var(--color-evergreen);
  outline-offset: -2px;
}
</style>
