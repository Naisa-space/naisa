<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiSkeleton, UiTextField, UiTooltip } from '@naisa/ui'
import { computed, onMounted, ref } from 'vue'

import { formatUpdatedAt, useVersionStore, type WorkspaceVersion } from '@/entities/workspace'
import { useLayoutEditorStore } from '@/features/edit-layout'

import PanelFrame from './PanelFrame.vue'

const editor = useLayoutEditorStore()
const versions = useVersionStore()
const name = ref('')
const busy = ref(false)
const error = ref('')
const canSave = computed(() => editor.saveState !== 'empty')

// 함께 편집하면 다른 참여자가 저장한 버전이 있을 수 있어 열 때마다 새로 받는다.
onMounted(() => {
  if (editor.shared && editor.workspace) void versions.load(editor.workspace.id, true)
})

async function run(action: () => Promise<void>, message: string) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await action()
  } catch {
    error.value = message
  }
  busy.value = false
}
const save = () =>
  run(async () => {
    const title = name.value.trim()
    if (!title) return
    await editor.saveVersion(title)
    name.value = ''
  }, '버전을 저장하지 못했어요. 잠시 후 다시 시도해 주세요.')
async function show(version?: WorkspaceVersion) {
  error.value = ''
  try {
    await editor.showVersion(version)
  } catch {
    error.value = '버전을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.'
  }
}
const restore = () =>
  run(async () => {
    if (editor.preview) await editor.restoreVersion(editor.preview)
  }, '복원하지 못했어요. 지금 작업은 그대로 있어요.')
</script>

<template>
  <PanelFrame title="버전 기록">
    <p v-if="!editor.preview && editor.isViewer" class="text-gray700-psm">
      보기 전용이라 버전을 저장하거나 복원할 수 없어요. 지난 버전은 볼 수 있어요.
    </p>
    <form v-else-if="!editor.preview" class="flex items-end gap-2" @submit.prevent="save">
      <div class="min-w-0 flex-1">
        <UiTextField v-model="name" label="버전 이름" maxlength="40" placeholder="버전 이름을 입력해 주세요" />
      </div>
      <UiButton type="submit" :loading="busy" :disabled="!canSave || !name.trim()">저장</UiButton>
    </form>
    <UiAlert v-else>
      지난 버전을 보고 있어요.
      <template v-if="!editor.isViewer">복원해도 지금 작업은 버전 기록에 남아요.</template>
    </UiAlert>
    <UiAlert v-if="error" variant="danger" class="mt-3">{{ error }}</UiAlert>

    <div v-if="versions.status === 'loading'" class="mt-5 flex flex-col gap-2">
      <UiSkeleton v-for="index in 3" :key="index" class="h-14" />
    </div>
    <UiAlert v-else-if="versions.status === 'error'" variant="danger" class="mt-5 items-center">
      버전 기록을 불러오지 못했어요
      <template #action>
        <UiButton
          size="sm"
          variant="dangerline"
          @click="editor.workspace && versions.load(editor.workspace.id)"
        >
          다시 시도
        </UiButton>
      </template>
    </UiAlert>
    <template v-else>
      <ul class="-mx-2 mt-5" aria-label="버전 목록">
        <li>
          <button
            type="button"
            :aria-current="!editor.preview ? 'true' : undefined"
            class="w-full rounded-input p-3 text-left text-sm font-semibold -outline-offset-2 aria-[current]:bg-green50 aria-[current]:text-evergreen"
            @click="show(undefined)"
          >
            지금 작업
          </button>
        </li>
        <li v-for="version in versions.items" :key="version.id">
          <button
            type="button"
            :aria-current="editor.preview?.id === version.id ? 'true' : undefined"
            :aria-busy="editor.opening === version.id ? 'true' : undefined"
            class="flex w-full items-center gap-2 rounded-input p-3 text-left -outline-offset-2 aria-[busy]:opacity-60 aria-[current]:bg-green50"
            @click="show(version)"
          >
            <span class="min-w-0 flex-1">
              <span class="block truncate text-sm font-semibold">
                {{ version.name || formatUpdatedAt(version.createdAt) }}
              </span>
              <span class="block text-gray500-small">
                <template v-if="version.name">{{ formatUpdatedAt(version.createdAt) }} · </template>
                <template v-if="version.name && version.savedBy">{{ version.savedBy }} · </template>
                페이지 {{ version.pageCount }}개
                <template v-if="editor.opening === version.id"> · 여는 중</template>
              </span>
            </span>
            <UiTooltip v-if="version.local" text="서버로 옮기기 전 이 브라우저에만 남은 버전이에요">
              <UiBadge>이 브라우저</UiBadge>
            </UiTooltip>
            <UiBadge v-else-if="!version.name">자동 저장</UiBadge>
          </button>
        </li>
      </ul>
      <p v-if="!versions.items.length" class="mt-2 text-gray700-psm">
        이름을 붙여 저장하면 언제든 그때의 모든 페이지로 돌아올 수 있어요. 작업 중에는 자동으로도
        남겨요.
        <template v-if="editor.shared">함께 편집하는 사람 모두가 같은 기록을 봐요.</template>
      </p>
    </template>

    <template v-if="editor.preview" #footer>
      <div class="flex gap-2">
        <UiButton variant="ghost" @click="show(undefined)">돌아가기</UiButton>
        <UiButton
          v-if="!editor.isViewer"
          class="flex-1"
          :loading="busy"
          :disabled="editor.locked"
          @click="restore"
          >이 버전으로 복원</UiButton
        >
      </div>
    </template>
  </PanelFrame>
</template>
