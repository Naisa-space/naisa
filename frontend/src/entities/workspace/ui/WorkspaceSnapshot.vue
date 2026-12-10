<script setup lang="ts">
import { UiSkeleton } from '@naisa/ui'
import { onBeforeUnmount, onMounted, ref, useTemplateRef, watch } from 'vue'

import type { Workspace } from '../model/types'
import type { SnapshotView } from '../scene/renderSnapshot'

/** 편집할 수 없는 3D 미리보기. 부모가 크기를 정한다. */
const props = defineProps<{ workspace: Workspace; view: SnapshotView; label: string }>()

const canvas = useTemplateRef<HTMLCanvasElement>('canvas')
const state = ref<'loading' | 'ready' | 'error'>('loading')
let observer: ResizeObserver | undefined

async function draw() {
  try {
    const { renderSnapshot } = await import('../scene')
    if (!canvas.value) return
    renderSnapshot(canvas.value, props.workspace, props.view)
    state.value = 'ready'
  } catch {
    state.value = 'error'
  }
}

onMounted(() => {
  observer = new ResizeObserver(() => void draw())
  observer.observe(canvas.value!)
})
onBeforeUnmount(() => observer?.disconnect())
watch(() => [props.workspace, props.view], draw)
</script>

<template>
  <div class="relative size-full overflow-hidden">
    <canvas ref="canvas" role="img" :aria-label="label" class="absolute inset-0 size-full" />
    <UiSkeleton v-if="state === 'loading'" class="absolute inset-0" />
    <p
      v-else-if="state === 'error'"
      class="absolute inset-0 flex items-center justify-center p-2 text-center text-gray500-small"
    >
      미리보기를 그리지 못했어요
    </p>
  </div>
</template>
