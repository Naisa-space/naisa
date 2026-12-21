<script setup lang="ts">
import { Copy, Pencil, Plus, Trash2 } from '@lucide/vue'
import { UiButton, UiModal, UiTooltip } from '@naisa/ui'
import { nextTick, ref, useTemplateRef } from 'vue'

import { type Page, PAGE_NAME_MAX, ParticipantAvatar, wallpaperOf } from '@/entities/workspace'
import { useLayoutEditorStore } from '@/features/edit-layout'

/** 한 집의 배치안 목록. 지난 버전을 볼 때는 그 버전의 페이지를 넘겨 보기만 한다. */
const editor = useLayoutEditorStore()
const renamingId = ref('')
const input = useTemplateRef<HTMLInputElement[]>('input')
const removing = ref<Page>()
const confirming = ref(false)

const viewersOf = (page: Page) =>
  editor.preview ? [] : editor.others.filter(({ pageId }) => pageId === page.id)

async function startRename(page: Page) {
  if (editor.readOnly) return
  renamingId.value = page.id
  await nextTick()
  input.value?.[0]?.select()
}
function finishRename(page: Page, event: Event) {
  // Esc로 취소하면 입력칸이 사라지면서 blur가 온다.
  if (renamingId.value !== page.id) return
  renamingId.value = ''
  editor.renamePage(page.id, (event.target as HTMLInputElement).value)
}
function askRemove(page: Page) {
  removing.value = page
  confirming.value = true
}
function remove() {
  if (removing.value) editor.removePage(removing.value.id)
  confirming.value = false
}
</script>

<template>
  <nav
    aria-label="페이지"
    class="flex shrink-0 border-gray200 bg-white max-xl:items-center max-xl:border-b xl:w-pages xl:flex-col xl:border-r"
  >
    <div class="flex items-center justify-between py-2 pr-2 pl-4 xl:pt-4">
      <h2 class="text-black-h4 max-xl:sr-only">페이지</h2>
      <UiTooltip text="같은 집 구조로 페이지 추가">
        <button
          type="button"
          aria-label="페이지 추가"
          :disabled="editor.readOnly"
          class="flex size-8 items-center justify-center rounded-button text-gray700 disabled:text-gray400"
          @click="editor.addPage"
        >
          <Plus class="size-4" aria-hidden="true" />
        </button>
      </UiTooltip>
    </div>
    <ul
      class="flex min-h-0 min-w-0 gap-1 p-2 max-xl:overflow-x-auto xl:flex-1 xl:flex-col xl:overflow-y-auto"
    >
      <li
        v-for="page in editor.pages"
        :key="page.id"
        class="flex shrink-0 items-center rounded-input"
        :class="page.id === editor.page?.id ? 'bg-green50' : ''"
      >
        <input
          v-if="renamingId === page.id"
          ref="input"
          :value="page.name"
          :maxlength="PAGE_NAME_MAX"
          aria-label="페이지 이름"
          class="m-1 h-8 w-full min-w-32 rounded-button border border-gray300 bg-white px-2 text-sm"
          @blur="finishRename(page, $event)"
          @keydown.enter="finishRename(page, $event)"
          @keydown.esc="renamingId = ''"
        />
        <template v-else>
          <button
            type="button"
            :aria-current="page.id === editor.page?.id ? 'page' : undefined"
            class="flex h-10 min-w-0 flex-1 items-center gap-2 rounded-input px-2 text-left text-sm text-gray700 -outline-offset-2 aria-[current]:font-bold aria-[current]:text-evergreen"
            @click="editor.openPage(page.id)"
            @dblclick="startRename(page)"
          >
            <UiTooltip :text="`벽지 ${wallpaperOf(page.wallpaper).label}`" class="shrink-0">
              <span
                class="size-4 rounded-full border border-gray300"
                :style="{ backgroundColor: `var(--color-${wallpaperOf(page.wallpaper).token})` }"
              />
            </UiTooltip>
            <span class="truncate max-xl:max-w-40">{{ page.name }}</span>
          </button>
          <ul
            v-if="viewersOf(page).length"
            :aria-label="`${page.name}을 보는 사람`"
            class="flex shrink-0 -space-x-3 pr-1"
          >
            <li v-for="viewer in viewersOf(page).slice(0, 3)" :key="viewer.connectionId">
              <ParticipantAvatar :participant="viewer" small />
            </li>
          </ul>
          <span
            v-if="page.id === editor.page?.id && !editor.readOnly"
            class="flex shrink-0 pr-1 text-gray500"
          >
            <UiTooltip text="이름 바꾸기">
              <button
                type="button"
                :aria-label="`${page.name} 이름 바꾸기`"
                class="flex size-7 items-center justify-center rounded-button"
                @click="startRename(page)"
              >
                <Pencil class="size-3.5" aria-hidden="true" />
              </button>
            </UiTooltip>
            <UiTooltip text="복제">
              <button
                type="button"
                :aria-label="`${page.name} 복제`"
                class="flex size-7 items-center justify-center rounded-button"
                @click="editor.duplicatePage(page.id)"
              >
                <Copy class="size-3.5" aria-hidden="true" />
              </button>
            </UiTooltip>
            <UiTooltip v-if="editor.pages.length > 1" text="삭제">
              <button
                type="button"
                :aria-label="`${page.name} 삭제`"
                class="flex size-7 items-center justify-center rounded-button"
                @click="askRemove(page)"
              >
                <Trash2 class="size-3.5" aria-hidden="true" />
              </button>
            </UiTooltip>
          </span>
        </template>
      </li>
    </ul>

    <UiModal v-model:open="confirming" title="페이지를 삭제할까요?">
      <p class="text-gray700-sub">
        ‘{{ removing?.name }}’의 배치가 사라져요. 다른 페이지는 그대로 남아요.
      </p>
      <template #actions>
        <UiButton variant="ghost" @click="confirming = false">취소</UiButton>
        <UiButton variant="danger" @click="remove">삭제하기</UiButton>
      </template>
    </UiModal>
  </nav>
</template>
