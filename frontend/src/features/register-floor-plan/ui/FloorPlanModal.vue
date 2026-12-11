<script setup lang="ts">
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { computed, onBeforeUnmount, ref, shallowRef, useId, watch } from 'vue'

import {
  fetchFloorPlanImage,
  type FloorPlan,
  type Page,
  type Room,
  saveFloorPlanImage,
} from '@/entities/workspace'
import { ApiClientError } from '@/shared/api'

import { IMAGE_TYPES, imageFileError, type PlanImage, readImage } from '../lib/imageFile'
import { findStructureErrors, type Line, mmPerPixel, rescaleRooms } from '../lib/structure'
import ScaleStep from './ScaleStep.vue'
import StructureStep from './StructureStep.vue'

/**
 * 평면도 등록: 이미지 → 기준 길이 → 방·문·창.
 * 워크스페이스의 페이지 하나에 적용한다. 이미 등록한 페이지에서는 마지막 단계만 다시 연다. 닫아도 입력한 내용은 남는다.
 */
const { workspaceId, page, initialFile } = defineProps<{
  workspaceId: string
  page: Page
  initialFile?: File
}>()
const emit = defineEmits<{
  complete: [plan: { rooms: Room[]; floorPlan: FloorPlan }]
}>()
const open = defineModel<boolean>('open', { required: true })

const step = ref<'image' | 'scale' | 'structure'>('image')
const image = shallowRef<PlanImage>()
const line = ref<Line>()
const length = ref<number | ''>('')
const scale = ref(1)
const rooms = shallowRef<Room[]>([])
const fileName = ref('')
const fileError = ref('')
const submitted = ref(false)
const status = ref<'idle' | 'busy' | 'failed'>('idle')
const imageMissing = ref(false)
/** 서버가 이미지를 받지 않은 이유. 없으면 일반 안내를 보여 준다. */
const failure = ref('')
const fileId = useId()

const editing = computed(() => (page.rooms.length ? page.floorPlan : undefined))
const title = computed(() => {
  if (editing.value) return '평면도 수정'
  return { image: '평면도 등록', scale: '기준 길이 맞추기', structure: '방·문·창 그리기' }[
    step.value
  ]
})
const errors = computed(() => findStructureErrors(rooms.value))
const measured = computed(() => mmPerPixel(line.value, Number(length.value)))
/** 이미지를 잃어버려도 구조는 고칠 수 있게 저장된 크기를 쓴다. */
const canvas = computed(() => {
  if (image.value) return image.value
  return { url: undefined, width: editing.value?.width ?? 1, height: editing.value?.depth ?? 1 }
})

function setImage(next?: PlanImage) {
  if (image.value) URL.revokeObjectURL(image.value.url)
  image.value = next
}
onBeforeUnmount(() => setImage())

watch(
  open,
  async (value) => {
    submitted.value = false
    status.value = 'idle'
    const plan = editing.value
    if (!value) return
    if (!plan) {
      if (!image.value) step.value = 'image'
      if (initialFile && !image.value) {
        fileError.value = imageFileError(initialFile) ?? ''
        if (!fileError.value) {
          try {
            setImage(await readImage(initialFile))
            fileName.value = initialFile.name
          } catch {
            fileError.value = '이미지를 열 수 없어요. 다른 파일을 선택해 주세요.'
          }
        }
      }
      return
    }
    step.value = 'structure'
    rooms.value = page.rooms
    scale.value = 1
    setImage()
    imageMissing.value = false
    status.value = 'busy'
    try {
      const blob = await fetchFloorPlanImage(workspaceId, plan.imageId)
      if (!blob) throw new Error('평면도 이미지가 없습니다.')
      const loaded = await readImage(blob)
      setImage(loaded)
      scale.value = plan.width / loaded.width
    } catch {
      imageMissing.value = true
    }
    status.value = 'idle'
  },
  { immediate: true },
)

async function chooseFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  // 같은 파일을 다시 골라도 change가 일어나게 비운다.
  input.value = ''
  if (!file) return
  fileError.value = imageFileError(file) ?? ''
  if (fileError.value) return
  try {
    setImage(await readImage(file))
    fileName.value = file.name
    line.value = undefined
    rooms.value = []
  } catch {
    fileError.value = '이미지를 열 수 없어요. 파일이 손상되지 않았는지 확인해 주세요.'
  }
}

function next() {
  submitted.value = true
  if (step.value === 'image') {
    if (!image.value) return
    step.value = 'scale'
  } else {
    if (!measured.value) return
    if (rooms.value.length && measured.value !== scale.value)
      rooms.value = rescaleRooms(rooms.value, measured.value / scale.value)
    scale.value = measured.value
    step.value = 'structure'
  }
  submitted.value = false
}
function back() {
  submitted.value = false
  status.value = 'idle'
  step.value = step.value === 'structure' ? 'scale' : 'image'
}

async function complete() {
  submitted.value = true
  if (!rooms.value.length || errors.value.size || status.value === 'busy') return
  const result = rooms.value.map((room) => ({ ...room, name: room.name.trim() }))
  if (editing.value) {
    emit('complete', { rooms: result, floorPlan: editing.value })
    open.value = false
    return
  }
  if (!image.value) return
  status.value = 'busy'
  const floorPlan = {
    imageId: crypto.randomUUID(),
    width: Math.round(image.value.width * scale.value),
    depth: Math.round(image.value.height * scale.value),
  }
  failure.value = ''
  try {
    await saveFloorPlanImage(workspaceId, floorPlan.imageId, image.value.blob)
  } catch (error) {
    // 형식·크기처럼 다시 시도해도 안 되는 이유는 서버의 안내를 그대로 보여 준다.
    if (error instanceof ApiClientError && error.code.startsWith('FLOOR_PLAN_'))
      failure.value = error.message
    status.value = 'failed'
    return
  }
  emit('complete', { rooms: result, floorPlan })
  open.value = false
}
</script>

<template>
  <UiModal v-model:open="open" :title="title" :size="step === 'image' ? 'md' : 'wide'" persistent>
    <div v-if="step === 'image'" class="flex flex-col gap-4">
      <div class="flex flex-col gap-1">
        <span class="text-gray700-label">평면도 이미지</span>
        <label
          class="flex cursor-pointer items-center gap-3 rounded-input border border-gray300 p-3 text-sm has-focus-visible:outline-2 has-focus-visible:outline-evergreen"
        >
          <input
            type="file"
            class="sr-only"
            aria-label="평면도 이미지"
            :accept="IMAGE_TYPES.join()"
            :aria-describedby="`${fileId}-hint`"
            @change="chooseFile"
          />
          <span class="rounded-button bg-green50 px-3 py-2 font-semibold text-evergreen">
            {{ image ? '다른 파일 선택' : '파일 선택' }}
          </span>
          <span class="min-w-0 truncate">{{ image ? fileName : '선택한 파일이 없어요' }}</span>
        </label>
        <p :id="`${fileId}-hint`" class="text-gray500-small">JPG·PNG, 10MB 이하</p>
      </div>
      <UiAlert v-if="fileError" variant="danger">{{ fileError }}</UiAlert>
      <UiAlert v-else-if="submitted && !image" variant="danger">
        평면도 이미지를 골라 주세요.
      </UiAlert>
      <img
        v-if="image"
        :src="image.url"
        alt="선택한 평면도"
        class="max-h-64 w-full rounded-input border border-gray200 object-contain"
      />
    </div>

    <ScaleStep
      v-else-if="step === 'scale' && image"
      v-model:line="line"
      v-model:length="length"
      :image="image"
      :line-error="submitted && !line ? '평면도 위에 선을 먼저 그어 주세요' : undefined"
      :length-error="
        submitted && line && !measured ? '500~50,000mm 사이로 입력해 주세요' : undefined
      "
    />

    <p
      v-else-if="editing && status === 'busy'"
      role="status"
      class="py-20 text-center text-gray700-sub"
    >
      평면도를 여는 중…
    </p>

    <template v-else>
      <UiAlert v-if="imageMissing" variant="warning" class="mb-4">
        평면도 이미지를 찾지 못했어요. 방과 문, 창은 그대로 고칠 수 있어요.
      </UiAlert>
      <StructureStep
        v-model:rooms="rooms"
        :url="canvas.url"
        :width="canvas.width"
        :height="canvas.height"
        :scale="scale"
        :errors="errors"
      />
      <UiAlert v-if="submitted && !rooms.length" variant="danger" class="mt-4">
        방을 하나 이상 그려 주세요.
      </UiAlert>
      <UiAlert v-else-if="submitted && errors.size" variant="danger" class="mt-4">
        ‘확인 필요’가 표시된 방을 먼저 고쳐 주세요.
      </UiAlert>
      <UiAlert v-if="status === 'failed'" variant="danger" class="mt-4">
        {{
          failure ||
          '평면도 이미지를 저장하지 못했어요. 그린 내용은 그대로 있으니 다시 시도해 주세요.'
        }}
      </UiAlert>
    </template>

    <template #actions>
      <UiButton v-if="step !== 'image' && !editing" variant="ghost" @click="back">이전</UiButton>
      <UiButton v-else variant="ghost" @click="open = false">취소</UiButton>
      <UiButton v-if="step !== 'structure'" @click="next">다음</UiButton>
      <UiButton v-else :loading="status === 'busy'" @click="complete">
        {{ editing ? '수정한 구조 적용하기' : '3D 공간 만들기' }}
      </UiButton>
    </template>
  </UiModal>
</template>
