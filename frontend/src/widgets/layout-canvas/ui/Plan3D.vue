<script setup lang="ts">
import { onBeforeUnmount, onMounted, shallowRef, useTemplateRef, watch } from 'vue'

import { formatNumber, type Room } from '@/entities/workspace'
import { useLayoutEditorStore } from '@/features/edit-layout'

import { createViewer, type Viewer, type ViewerLabel } from '../lib/createViewer'

const emit = defineEmits<{ failed: [] }>()
const editor = useLayoutEditorStore()
const container = useTemplateRef<HTMLElement>('container')
const labels = shallowRef<ViewerLabel[]>([])
let viewer: Viewer | undefined

const sync = () =>
  viewer?.update({
    rooms: editor.rooms,
    furniture: editor.furniture,
    wallpaper: editor.page?.wallpaper ?? 'ivory',
    selectedId: editor.selectedId,
    collisionIds: new Set(
      [...editor.issues].flatMap(([id, issues]) =>
        issues.some(({ type }) => type === 'collision') ? [id] : [],
      ),
    ),
  })

onMounted(() => {
  try {
    viewer = createViewer(container.value!, {
      select: editor.select,
      dragStart: editor.checkpoint,
      drag: editor.dragFurniture,
      labels: (next) => (labels.value = next),
    })
    sync()
  } catch {
    emit('failed')
  }
})
onBeforeUnmount(() => viewer?.dispose())
watch(() => [editor.page, editor.selectedId], sync)

const itemOf = (id: string) => editor.furniture.find((item) => item.id === id)

defineExpose({
  zoom: (factor: number) => viewer?.zoom(factor),
  fit: (room?: Room) => viewer?.fit(room),
})
</script>

<template>
  <div class="relative size-full overflow-hidden">
    <div ref="container" class="absolute inset-0" />
    <template v-for="label in labels" :key="label.id">
      <button
        v-if="itemOf(label.id)"
        type="button"
        tabindex="-1"
        class="absolute top-0 left-0 flex h-6 min-w-6 items-center justify-center rounded-full border-2 border-white px-1 text-xs font-bold tabular-nums shadow-card"
        :class="
          editor.selectedId === label.id
            ? 'z-10 bg-evergreen text-white'
            : 'bg-white text-evergreen'
        "
        :style="{ transform: `translate(-50%, -50%) translate(${label.left}px, ${label.top}px)` }"
        :aria-label="`${formatNumber(itemOf(label.id)!.number)} ${itemOf(label.id)!.name} 선택`"
        @click="editor.select(label.id)"
      >
        {{ formatNumber(itemOf(label.id)!.number) }}
      </button>
    </template>
  </div>
</template>
