<script setup lang="ts">
import { Redo2, Undo2 } from '@lucide/vue'
import { UiBadge, UiButton, UiIconNav } from '@naisa/ui'
import homeIcon from '@naisa/ui/assets/nav-home.webp'
import workspacesIcon from '@naisa/ui/assets/nav-workspaces.webp'
import { computed } from 'vue'

import { useLayoutEditorStore } from '@/features/edit-layout'

const editor = useLayoutEditorStore()

const saveLabel = {
  empty: '방을 만들면 저장돼요',
  saving: '저장 중…',
  saved: '이 브라우저에 저장됨',
  failed: '저장하지 못했어요',
}
const history = computed(() => [
  { label: '실행 취소', icon: Undo2, run: editor.undo, enabled: editor.canUndo },
  { label: '다시 실행', icon: Redo2, run: editor.redo, enabled: editor.canRedo },
])

function rename(event: Event) {
  const input = event.target as HTMLInputElement
  editor.rename(input.value)
  input.value = editor.workspace?.name ?? ''
}
</script>

<template>
  <header
    class="relative z-20 flex h-workspace-header shrink-0 items-center gap-3 border-b border-gray200 bg-white px-4"
  >
    <RouterLink to="/" aria-label="home" class="group rounded-card">
      <UiIconNav :src="homeIcon" label="home" />
    </RouterLink>
    <input
      :value="editor.workspace?.name"
      aria-label="워크스페이스 이름"
      maxlength="40"
      class="h-9 w-56 min-w-0 rounded-button border border-transparent px-2 text-black-h4 hover:border-gray300"
      @change="rename"
      @keydown.enter="($event.target as HTMLInputElement).blur()"
    />
    <UiBadge variant="role" class="max-md:hidden">소유자</UiBadge>
    <p
      role="status"
      class="text-xs font-medium whitespace-nowrap max-sm:hidden"
      :class="editor.saveState === 'failed' ? 'text-red600-error' : 'text-gray500'"
    >
      {{ saveLabel[editor.saveState] }}
    </p>
    <UiButton
      v-if="editor.saveState === 'failed'"
      size="sm"
      variant="dangerline"
      @click="editor.save"
    >
      다시 시도
    </UiButton>

    <div class="ml-auto flex items-center gap-2">
      <button
        v-for="action in history"
        :key="action.label"
        type="button"
        :aria-label="action.label"
        :title="action.label"
        :disabled="!action.enabled"
        class="flex size-9 items-center justify-center rounded-button text-gray700 not-disabled:hover:bg-gray100 disabled:cursor-not-allowed disabled:text-gray400-disabled"
        @click="action.run"
      >
        <component :is="action.icon" class="size-4" aria-hidden="true" />
      </button>
      <span title="준비 중이에요" class="flex gap-2 max-lg:hidden">
        <UiButton size="sm" variant="outline" disabled>초대</UiButton>
        <UiButton size="sm" variant="outline" disabled>공유</UiButton>
      </span>
      <RouterLink to="/work-spaces" aria-label="work-spaces" class="group rounded-card">
        <UiIconNav :src="workspacesIcon" label="work-spaces" />
      </RouterLink>
    </div>
  </header>
</template>
