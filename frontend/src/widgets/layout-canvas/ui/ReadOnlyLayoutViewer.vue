<script setup lang="ts">
import { UiAlert } from '@naisa/ui'
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

import type { PublicLayoutPage } from '@/entities/layout-share'
import type { Page } from '@/entities/workspace'

import { createViewer, type Viewer, type ViewerLabel } from '../lib/createViewer'

const props = defineProps<{ page: PublicLayoutPage | Page }>()
const emit = defineEmits<{ failed: [] }>()
const container = ref<HTMLElement>()
const failed = ref(false)
const labels = ref<ViewerLabel[]>([])
let viewer: Viewer | undefined

const furnitureNumber = (id: string) => {
  const item = props.page.furniture.find((furniture) => furniture.id === id)
  return item ? String(item.number).padStart(2, '0') : ''
}

function update() {
  viewer?.update({
    // 공개 응답은 정하지 않은 문 방향을 null로 준다. 화면 모델은 비워 둔 것으로 본다.
    rooms: props.page.rooms.map((room) => ({
      ...room,
      openings: room.openings.map(({ hinge, swing, doorType, ...opening }) => ({
        ...opening,
        hinge: hinge ?? undefined,
        swing: swing ?? undefined,
        doorType: doorType ?? undefined,
      })),
      openTo: room.openTo ?? [],
    })),
    furniture: props.page.furniture,
    wallpaper: props.page.wallpaper,
    collisionIds: new Set(),
  })
}

onMounted(() => {
  if (!container.value || !props.page.rooms.length) return
  try {
    viewer = createViewer(container.value, {
      select: () => undefined,
      dragStart: () => undefined,
      drag: () => undefined,
      labels: (next) => (labels.value = next),
      moving: () => undefined,
      readOnly: true,
    })
    update()
  } catch {
    failed.value = true
    emit('failed')
  }
})

watch(() => props.page, update)
onBeforeUnmount(() => viewer?.dispose())
</script>

<template>
  <div class="relative min-h-[26rem] overflow-hidden rounded-card bg-gray100">
    <div v-if="page.rooms.length && !failed" ref="container" class="absolute inset-0" />
    <span
      v-for="label in labels"
      v-show="!failed"
      :key="label.id"
      class="pointer-events-none absolute z-10 -translate-x-1/2 -translate-y-1/2 rounded-full bg-evergreen px-1.5 py-0.5 text-xs font-bold text-white shadow"
      :style="{ left: `${label.left}px`, top: `${label.top}px` }"
      :aria-label="`${furnitureNumber(label.id)}번 가구`"
    >
      {{ furnitureNumber(label.id) }}
    </span>
    <UiAlert v-if="failed" variant="danger" class="absolute inset-x-4 top-4">
      이 기기에서 3D 배치도를 표시하지 못했어요. 다른 브라우저에서 다시 확인해 주세요.
    </UiAlert>
    <div
      v-else-if="!page.rooms.length"
      class="flex size-full min-h-[26rem] items-center justify-center p-6 text-gray700-sub"
    >
      표시할 방 정보가 없어요.
    </div>
  </div>
</template>
