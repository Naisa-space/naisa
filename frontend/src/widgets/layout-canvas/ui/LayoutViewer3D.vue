<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

import type { Furniture, Room, Wallpaper } from '@/entities/workspace'

import { createViewer, type Viewer, type ViewerLabel } from '../lib/createViewer'

/**
 * 편집기 저장소(useLayoutEditorStore) 없이 쓰는 3D 배치 보기. 메인의 배치 체험처럼 자기 상태를 가진 화면이 쓴다.
 * 시점을 돌리고 당길 수 있고, 가구를 끌면 drag로 새 위치를 알린다.
 */
const props = defineProps<{
  rooms: Room[]
  furniture: Furniture[]
  selectedId?: string
  /** 빨갛게 보일 가구(겹침·문 막힘) */
  collisionIds: ReadonlySet<string>
  wallpaper?: Wallpaper
}>()
const emit = defineEmits<{ select: [id?: string]; drag: [id: string, x: number, z: number]; failed: [] }>()

const container = ref<HTMLElement>()
const labels = ref<ViewerLabel[]>([])
let viewer: Viewer | undefined

const numberOf = (id: string) => {
  const item = props.furniture.find((entry) => entry.id === id)
  return item ? String(item.number).padStart(2, '0') : ''
}
const sync = () =>
  viewer?.update({
    rooms: props.rooms,
    furniture: props.furniture,
    wallpaper: props.wallpaper ?? 'ivory',
    selectedId: props.selectedId,
    collisionIds: props.collisionIds,
  })

onMounted(() => {
  try {
    viewer = createViewer(container.value!, {
      select: (id) => emit('select', id),
      dragStart: () => undefined,
      drag: (id, x, z) => emit('drag', id, x, z),
      labels: (next) => (labels.value = next),
      moving: () => undefined,
    })
    sync()
  } catch {
    emit('failed')
  }
})
watch(() => [props.rooms, props.furniture, props.selectedId, props.collisionIds], sync)
onBeforeUnmount(() => viewer?.dispose())

/** 확대·축소 단추용. factor가 1보다 크면 가까이 간다. */
defineExpose({ zoom: (factor: number) => viewer?.zoom(factor), fit: () => viewer?.fit() })
</script>

<template>
  <div class="relative size-full overflow-hidden">
    <div ref="container" class="absolute inset-0" />
    <span
      v-for="label in labels"
      :key="label.id"
      class="pointer-events-none absolute z-10 -translate-x-1/2 -translate-y-1/2 rounded-full bg-evergreen px-1.5 py-0.5 text-xs font-bold text-white shadow"
      :style="{ left: `${label.left}px`, top: `${label.top}px` }"
      aria-hidden="true"
    >
      {{ numberOf(label.id) }}
    </span>
  </div>
</template>
