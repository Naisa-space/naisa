<script setup lang="ts">
import { Minus, Plus } from '@lucide/vue'
import { onBeforeUnmount, onMounted, ref, useTemplateRef } from 'vue'

import type { Point } from '../lib/structure'

/** 평면도 이미지 위에서 그리는 바탕. 좌표는 모두 이미지 px이다. */
const { width, height } = defineProps<{
  url?: string
  width: number
  height: number
  label: string
}>()
const emit = defineEmits<{
  start: [point: Point]
  move: [point: Point]
  end: [cancelled: boolean]
}>()

const svg = useTemplateRef<SVGSVGElement>('svg')
const zoom = ref(1)
/** 화면 1px이 나타내는 이미지 px. 선 굵기와 글자 크기를 일정하게 유지한다. */
const unit = ref(1)
let observer: ResizeObserver | undefined
let active = false

onMounted(() => {
  observer = new ResizeObserver(([entry]) => {
    if (entry?.contentRect.width) unit.value = width / entry.contentRect.width
  })
  observer.observe(svg.value!)
})
onBeforeUnmount(() => observer?.disconnect())

function toPoint(event: PointerEvent): Point {
  const rect = svg.value!.getBoundingClientRect()
  const clamp = (value: number, max: number) => Math.min(Math.max(value, 0), max)
  return {
    x: clamp(((event.clientX - rect.left) / rect.width) * width, width),
    z: clamp(((event.clientY - rect.top) / rect.height) * height, height),
  }
}
function onPointerDown(event: PointerEvent) {
  if (event.button !== 0 || active) return
  active = true
  svg.value!.setPointerCapture(event.pointerId)
  emit('start', toPoint(event))
}
function onPointerMove(event: PointerEvent) {
  if (active) emit('move', toPoint(event))
}
function finish(cancelled: boolean) {
  if (!active) return
  active = false
  emit('end', cancelled)
}
</script>

<template>
  <div class="relative min-w-0">
    <!-- 작은 화면에서도 전체가 보이도록 높이에 맞춰 너비를 줄인다. -->
    <div class="h-[52dvh] overflow-auto rounded-input border border-gray300 bg-gray100">
      <svg
        ref="svg"
        role="img"
        :aria-label="label"
        :viewBox="`0 0 ${width} ${height}`"
        class="mx-auto block cursor-crosshair touch-none bg-white select-none"
        :style="{
          width: `calc(min(100%, 52dvh * ${width / height}) * ${zoom})`,
          aspectRatio: `${width} / ${height}`,
        }"
        @pointerdown="onPointerDown"
        @pointermove="onPointerMove"
        @pointerup="finish(false)"
        @pointercancel="finish(true)"
      >
        <image v-if="url" :href="url" :width="width" :height="height" />
        <slot :unit="unit" />
      </svg>
    </div>
    <div
      class="absolute right-4 bottom-4 flex overflow-hidden rounded-input border border-gray200 bg-white"
    >
      <button
        type="button"
        aria-label="평면도 축소"
        class="flex size-9 items-center justify-center text-gray700 -outline-offset-2 hover:bg-gray100 disabled:text-gray400"
        :disabled="zoom <= 1"
        @click="zoom -= 0.5"
      >
        <Minus class="size-4" aria-hidden="true" />
      </button>
      <button
        type="button"
        aria-label="평면도 확대"
        class="flex size-9 items-center justify-center text-gray700 -outline-offset-2 hover:bg-gray100 disabled:text-gray400"
        :disabled="zoom >= 4"
        @click="zoom += 0.5"
      >
        <Plus class="size-4" aria-hidden="true" />
      </button>
    </div>
  </div>
</template>
