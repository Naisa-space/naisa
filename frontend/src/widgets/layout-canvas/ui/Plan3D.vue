<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, useTemplateRef, watch } from 'vue'

import { formatNumber, type Room } from '@/entities/workspace'
import { useLayoutEditorStore } from '@/features/edit-layout'

import { createViewer, type Viewer, type ViewerLabel } from '../lib/createViewer'

const emit = defineEmits<{ failed: [] }>()
const editor = useLayoutEditorStore()
const container = useTemplateRef<HTMLElement>('container')
let viewer: Viewer | undefined

/**
 * 이름표 위치는 시점을 돌리는 동안 매 프레임 바뀐다. 반응형 상태로 두면 버튼을 모두 다시 그려
 * 가구가 많을 때 프레임이 떨어지므로, 위치는 화면 요소에 바로 쓴다.
 */
const positions = new Map<string, string>()
/**
 * 시점을 돌리는 동안에는 이름표 100개가 매 프레임 움직인다. 흐린 그림자를 매번 다시 그리는 비용이 커서
 * 움직이는 동안에만 그림자를 끈다. 멈추면 다시 보인다.
 */
const moving = ref(false)
const labelElements = new Map<string, HTMLElement>()
/** 요소마다 마지막으로 쓴 위치. 가구 하나를 끌 때 나머지 이름표는 스타일을 다시 계산하지 않게 한다. */
const placed = new WeakMap<HTMLElement, string>()
const transformOf = (id: string) => positions.get(id)
function setLabel(id: string, element: unknown) {
  if (element instanceof HTMLElement) labelElements.set(id, element)
  else labelElements.delete(id)
}
function placeLabels(labels: ViewerLabel[]) {
  for (const { id, left, top } of labels) {
    const transform = `translate(-50%, -50%) translate(${left}px, ${top}px)`
    positions.set(id, transform)
    const element = labelElements.get(id)
    if (!element || placed.get(element) === transform) continue
    placed.set(element, transform)
    element.style.transform = transform
    element.style.visibility = ''
  }
}

const sync = () =>
  viewer?.update({
    rooms: editor.rooms,
    furniture: editor.furniture,
    wallpaper: editor.page?.wallpaper ?? 'ivory',
    selectedId: editor.selectedId,
    sunlight: editor.sun?.plan,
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
      labels: placeLabels,
      moving: (value) => (moving.value = value),
    })
    sync()
  } catch {
    emit('failed')
  }
})
onBeforeUnmount(() => viewer?.dispose())
// 2D로 보는 동안에는 숨어 있으므로 맞추지 않는다. 3D로 돌아오면 그때 맞춘다.
watch(
  () => [editor.page, editor.selectedId, editor.sun?.plan.azimuth, editor.sun?.plan.altitude],
  () => editor.mode === '3d' && sync(),
)
watch(
  () => editor.mode,
  (mode) => mode === '3d' && sync(),
)

defineExpose({
  zoom: (factor: number) => viewer?.zoom(factor),
  fit: (room?: Room) => viewer?.fit(room),
})
</script>

<template>
  <div class="group relative size-full overflow-hidden" :data-moving="moving || undefined">
    <div ref="container" class="absolute inset-0" />
    <!-- 끄는 동안 가구 목록이 계속 바뀌어도, 번호·이름·선택이 같은 이름표는 다시 그리지 않는다. -->
    <button
      v-for="item in editor.furniture"
      :key="item.id"
      v-memo="[item.number, item.name, editor.selectedId === item.id]"
      :ref="(element) => setLabel(item.id, element)"
      type="button"
      tabindex="-1"
      class="absolute top-0 left-0 flex h-6 min-w-6 items-center justify-center rounded-full border-2 border-white px-1 text-xs font-bold tabular-nums shadow-card group-data-moving:shadow-none"
      :class="
        editor.selectedId === item.id ? 'z-10 bg-evergreen text-white' : 'bg-white text-evergreen'
      "
      :style="transformOf(item.id) ? { transform: transformOf(item.id) } : { visibility: 'hidden' }"
      :aria-label="`${formatNumber(item.number)} ${item.name} 선택`"
      @click="editor.select(item.id)"
    >
      {{ formatNumber(item.number) }}
    </button>
  </div>
</template>
