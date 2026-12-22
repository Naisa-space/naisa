<script setup lang="ts">
import { Maximize, Minus, Pencil, Plus, Sun } from '@lucide/vue'
import {
  UiAlert,
  UiButton,
  UiEmptyState,
  UiSegmentedControl,
  UiSelect,
  UiSkeleton,
  UiTooltip,
} from '@naisa/ui'
import characterPlan from '@naisa/ui/assets/character-plan.webp'
import { computed, defineAsyncComponent, h, ref, useTemplateRef, watch } from 'vue'

import { type Room, roomTypeHint } from '@/entities/workspace'
import {
  RenameRoomModal,
  SunlightPanel,
  useLayoutEditorStore,
  type ViewMode,
} from '@/features/edit-layout'

import Plan2D from './Plan2D.vue'

interface PlanView {
  fit: (room?: Room) => void
  zoom: (factor: number) => void
}

const emit = defineEmits<{ register: [] }>()
const editor = useLayoutEditorStore()
/** 방 이름을 드롭다운 옆 연필 버튼으로 바로 바꾼다. 보기 전용이면 숨긴다. */
const canRename = computed(() => !editor.readOnly && !editor.isViewer && !editor.locked)
const renameOpen = ref(false)
const failed = ref(false)
const attempt = ref(0)
const Plan3D = computed(() => {
  // 다시 시도할 때마다 새로 불러온다.
  void attempt.value
  return defineAsyncComponent({
    loader: () => import('./Plan3D.vue'),
    loadingComponent: () => h(UiSkeleton, { class: 'size-full' }),
    delay: 100,
    onError: (_error, _retry, fail) => {
      onFailed()
      fail()
    },
  })
})

const plan2d = useTemplateRef<PlanView>('plan2d')
const plan3d = useTemplateRef<PlanView>('plan3d')
const views = computed(() => (editor.mode === '3d' ? plan3d.value : plan2d.value))
const focusedRoom = computed(() => editor.rooms.find(({ id }) => id === editor.focusedRoomId))

const modes: { value: ViewMode; label: string }[] = [
  { value: '2d', label: '2D' },
  { value: '3d', label: '3D' },
]
const tools = [
  { label: '확대', icon: Plus, run: () => views.value?.zoom(1.25) },
  { label: '축소', icon: Minus, run: () => views.value?.zoom(0.8) },
  { label: '전체 보기', icon: Maximize, run: () => showAll() },
]

function showAll() {
  editor.focusedRoomId = ''
  fitAll()
}
function fitAll(room?: Room) {
  plan2d.value?.fit(room)
  plan3d.value?.fit(room)
}
watch(focusedRoom, (room, previous) => {
  if (room?.id !== previous?.id) fitAll(room)
})
watch(
  () => editor.rooms.map(({ x, z, width, depth }) => [x, z, width, depth].join(':')).join(),
  () => fitAll(focusedRoom.value),
  { flush: 'post' },
)

function onFailed() {
  failed.value = true
  editor.mode = '2d'
}
function retry() {
  failed.value = false
  attempt.value++
  editor.mode = '3d'
}

const STEP = 50
const arrows: Record<string, [number, number]> = {
  ArrowUp: [0, -STEP],
  ArrowDown: [0, STEP],
  ArrowLeft: [-STEP, 0],
  ArrowRight: [STEP, 0],
}
function onKeydown(event: KeyboardEvent) {
  if (!editor.selected) return
  const arrow = arrows[event.key]
  if (arrow) editor.nudgeSelected(...arrow)
  else if (event.code === 'KeyR' && !event.ctrlKey && !event.metaKey) editor.rotateSelected()
  else if (event.key === 'Delete' || event.key === 'Backspace') editor.removeSelected()
  else if (event.key === 'Escape') editor.select(undefined)
  else return
  event.preventDefault()
}
</script>

<template>
  <section class="relative min-h-0 min-w-0 overflow-hidden bg-gray100" aria-label="배치 캔버스">
    <div
      v-if="!editor.rooms.length"
      class="flex size-full items-center justify-center overflow-auto p-6"
    >
      <UiEmptyState
        :image="characterPlan"
        title="이 집의 평면도를 등록해 주세요"
        description="평면도 이미지를 올리면 AI가 방·문·창문을 읽어 줘요. 이미지가 없으면 작업 패널에서 방 치수를 직접 넣을 수도 있어요."
      >
        <div v-if="!editor.readOnly" class="flex flex-wrap justify-center gap-2">
          <UiButton @click="emit('register')">평면도 이미지 등록</UiButton>
          <UiButton variant="outline" @click="editor.startWithSample">
            예시 평면도로 시작하기
          </UiButton>
        </div>
      </UiEmptyState>
    </div>

    <template v-else>
      <div
        class="absolute inset-0 -outline-offset-2"
        tabindex="0"
        role="application"
        aria-label="가구 배치. 선택한 가구를 방향키로 옮기고 R로 돌리고 Delete로 지울 수 있어요"
        @keydown="onKeydown"
      >
        <Plan2D v-show="editor.mode === '2d'" ref="plan2d" />
        <component
          :is="Plan3D"
          v-if="!failed"
          v-show="editor.mode === '3d'"
          ref="plan3d"
          @failed="onFailed"
        />
      </div>

      <div
        class="pointer-events-none absolute inset-x-4 top-4 flex items-start justify-between gap-2"
      >
        <div class="pointer-events-auto flex items-center gap-2">
          <UiSelect
            v-model="editor.focusedRoomId"
            aria-label="방 선택"
            class="w-48 font-semibold shadow-card"
            :options="[
              { value: '', label: '전체 공간' },
              ...editor.rooms.map((room) => ({
                value: room.id,
                label: room.name,
                hint: roomTypeHint(room),
              })),
            ]"
          />
          <UiTooltip v-if="focusedRoom && canRename" text="방 이름 바꾸기">
            <button
              type="button"
              :aria-label="`${focusedRoom.name} 이름 바꾸기`"
              class="flex size-10 items-center justify-center rounded-input bg-white text-gray700 shadow-card"
              @click="renameOpen = true"
            >
              <Pencil class="size-4" aria-hidden="true" />
            </button>
          </UiTooltip>
        </div>
        <div class="flex flex-col items-end gap-2">
          <div class="flex gap-2">
            <button
              v-if="!failed"
              type="button"
              class="pointer-events-auto flex h-10 items-center gap-1.5 rounded-input border px-3 text-sm font-semibold"
              :class="
                editor.sunlight
                  ? 'border-evergreen bg-evergreen text-white'
                  : 'border-gray200 bg-white text-gray700'
              "
              :aria-pressed="!!editor.sunlight"
              @click="editor.toggleSunlight"
            >
              <Sun class="size-4" aria-hidden="true" />
              채광
            </button>
            <UiSegmentedControl
              v-model="editor.mode"
              class="pointer-events-auto"
              label="보기 방식"
              :options="failed ? modes.slice(0, 1) : modes"
            />
          </div>
          <!-- 확대·축소·전체 보기. 오른쪽 아래의 챗봇 버튼과 겹치지 않게 보기 방식 밑에 둔다. -->
          <div
            class="pointer-events-auto flex flex-col overflow-hidden rounded-input border border-gray200 bg-white shadow-card"
          >
            <UiTooltip v-for="tool in tools" :key="tool.label" :text="tool.label">
              <button
                type="button"
                :aria-label="tool.label"
                class="flex size-10 items-center justify-center text-gray700 -outline-offset-2"
                @click="tool.run"
              >
                <component :is="tool.icon" class="size-4" aria-hidden="true" />
              </button>
            </UiTooltip>
          </div>
          <SunlightPanel v-if="editor.sunlight && editor.mode === '3d'" />
        </div>
      </div>

      <UiAlert
        v-if="failed"
        variant="danger"
        class="absolute bottom-4 left-4 max-w-sm items-center"
      >
        3D 화면을 열지 못해 2D로 보여 드려요
        <template #action>
          <UiButton size="sm" variant="dangerline" @click="retry">다시 시도</UiButton>
        </template>
      </UiAlert>

    </template>
    <RenameRoomModal v-model:open="renameOpen" :room="focusedRoom" />
  </section>
</template>
