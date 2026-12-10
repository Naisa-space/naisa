<script setup lang="ts">
import { X } from '@lucide/vue'
import { onMounted, useId, useTemplateRef, watch } from 'vue'

/** 네이티브 <dialog>라서 포커스 가두기와 닫은 뒤 포커스 복귀를 브라우저가 처리한다. */
const { size = 'md', persistent = false } = defineProps<{
  title: string
  size?: 'md' | 'wide'
  /** 작업 중 실수로 닫히지 않게 바깥을 눌러도 닫지 않는다. */
  persistent?: boolean
}>()
const open = defineModel<boolean>('open', { required: true })
const dialog = useTemplateRef<HTMLDialogElement>('dialog')
const titleId = useId()

function sync() {
  if (open.value && !dialog.value?.open) dialog.value?.showModal()
  if (!open.value && dialog.value?.open) dialog.value.close()
}

onMounted(sync)
watch(open, sync, { flush: 'post' })
</script>

<template>
  <dialog
    ref="dialog"
    :aria-labelledby="titleId"
    class="m-auto w-[calc(100%-32px)] rounded-card bg-white p-6 shadow-float backdrop:bg-black/40"
    :class="size === 'wide' ? 'max-w-modal-wide' : 'max-w-modal'"
    @close="open = false"
    @click.self="persistent || (open = false)"
  >
    <header class="flex items-start justify-between gap-4">
      <h2 :id="titleId" class="text-black-h2">{{ title }}</h2>
      <button
        type="button"
        aria-label="닫기"
        class="flex size-8 items-center justify-center rounded-button text-gray700 hover:bg-gray100"
        @click="open = false"
      >
        <X class="size-5" aria-hidden="true" />
      </button>
    </header>
    <div class="mt-4"><slot /></div>
    <footer v-if="$slots.actions" class="mt-6 flex justify-end gap-2">
      <slot name="actions" />
    </footer>
  </dialog>
</template>
