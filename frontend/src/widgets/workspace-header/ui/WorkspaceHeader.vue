<script setup lang="ts">
import { Redo2, Undo2 } from '@lucide/vue'
import { UiBadge, UiButton, UiIconNav } from '@naisa/ui'
import homeIcon from '@naisa/ui/assets/nav-home.webp'
import workspacesIcon from '@naisa/ui/assets/nav-workspaces.webp'
import { computed, ref } from 'vue'

import { ParticipantAvatar, ROLE_LABEL } from '@/entities/workspace'
import { useLayoutEditorStore } from '@/features/edit-layout'

const emit = defineEmits<{ share: []; invite: []; layoutShare: [] }>()
const editor = useLayoutEditorStore()
const renameFailed = ref(false)

const role = computed(() => editor.shared?.role ?? 'OWNER')
const status = computed(() => {
  if (renameFailed.value) return '이름을 바꾸지 못했어요'
  if (editor.shared && editor.connection !== 'online') return '연결이 끊겼어요'
  return {
    empty: '방을 만들면 저장돼요',
    saving: '저장 중…',
    saved: editor.shared ? '서버에 저장됨' : '이 브라우저에 저장됨',
    failed: '저장하지 못했어요',
  }[editor.saveState]
})
/** 같은 사람이 여러 탭으로 들어와도 한 번만 보여 준다. */
const people = computed(() => [
  ...new Map(editor.others.map((participant) => [participant.userId, participant])).values(),
])
const history = computed(() => [
  { label: '실행 취소', icon: Undo2, run: editor.undo, enabled: editor.canUndo },
  { label: '다시 실행', icon: Redo2, run: editor.redo, enabled: editor.canRedo },
])

async function rename(event: Event) {
  const input = event.target as HTMLInputElement
  renameFailed.value = false
  try {
    await editor.rename(input.value)
    input.value = editor.workspace?.name ?? ''
  } catch {
    // 다시 시도할 수 있게 입력한 이름을 남긴다.
    renameFailed.value = true
  }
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
      :readonly="role !== 'OWNER'"
      class="h-9 w-56 min-w-0 rounded-button border border-transparent px-2 text-black-h4 hover:border-gray300"
      @change="rename"
      @keydown.enter="($event.target as HTMLInputElement).blur()"
    />
    <UiBadge variant="role" class="max-md:hidden">{{ ROLE_LABEL[role] }}</UiBadge>
    <p
      role="status"
      class="text-xs font-medium whitespace-nowrap max-sm:hidden"
      :class="editor.saveState === 'failed' || renameFailed ? 'text-red600-error' : 'text-gray500'"
    >
      {{ status }}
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
      <ul v-if="people.length" aria-label="함께 보는 사람" class="flex -space-x-2">
        <li v-for="person in people.slice(0, 4)" :key="person.userId">
          <ParticipantAvatar :participant="person" />
        </li>
        <li v-if="people.length > 4" class="pl-3 text-xs font-semibold text-gray700">
          +{{ people.length - 4 }}
        </li>
      </ul>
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
      <UiButton
        v-if="!editor.shared && editor.saveState === 'saved'"
        size="sm"
        @click="emit('share')"
      >
        함께 작업
      </UiButton>
      <UiButton v-if="editor.shared" size="sm" variant="outline" @click="emit('invite')">
        초대
      </UiButton>
      <span v-else title="함께 작업을 눌러 서버로 옮기면 초대할 수 있어요" class="max-lg:hidden">
        <UiButton size="sm" variant="outline" disabled>초대</UiButton>
      </span>
      <UiButton
        v-if="editor.shared && role === 'OWNER'"
        size="sm"
        variant="outline"
        @click="emit('layoutShare')"
      >공유</UiButton>
      <RouterLink to="/work-spaces" aria-label="work-spaces" class="group rounded-card">
        <UiIconNav :src="workspacesIcon" label="work-spaces" />
      </RouterLink>
    </div>
  </header>
</template>
