<script setup lang="ts">
import { LoaderCircle } from '@lucide/vue'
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
import { resizeImage } from '@/shared/lib/resizeImage'
import { waitForJob } from '@/shared/lib/waitForJob'

import {
  fetchFloorPlanScan,
  requestFloorPlanScan,
  type ScannedLayout,
} from '../api/floorPlanScanApi'
import { IMAGE_TYPES, imageFileError, type PlanImage, readImage } from '../lib/imageFile'
import { scaleLineOf, scaleOf, toRooms } from '../lib/recognizedLayout'
import { findStructureErrors, type Line, mmPerPixel, rescaleRooms } from '../lib/structure'
import RescanBar from './RescanBar.vue'
import ScaleStep from './ScaleStep.vue'
import StructureStep from './StructureStep.vue'

/**
 * 평면도 등록: 이미지 → AI 인식 → 방·문·창 확인·수정 → 3D.
 * AI 결과가 마음에 들지 않으면 직접 고치거나, 알려 줄 점을 덧붙여 다시 인식한다. 축척은 '이전'의 기준 길이 단계에서 고친다.
 * 인식이 실패하면 이유를 보여 주고 이미지 단계에서 다시 시도한다.
 * 워크스페이스의 페이지 하나에 적용한다. 이미 등록한 페이지에서는 마지막 단계만 다시 연다. 닫아도 입력한 내용은 남는다.
 */
const {
  workspaceId,
  page,
  initialFile,
  scan = requestFloorPlanScan,
  poll = fetchFloorPlanScan,
} = defineProps<{
  workspaceId: string
  page: Page
  initialFile?: File
  /** 스토리와 테스트에서 서버 대신 쓴다. */
  scan?: typeof requestFloorPlanScan
  poll?: typeof fetchFloorPlanScan
}>()
const emit = defineEmits<{
  complete: [plan: { rooms: Room[]; floorPlan: FloorPlan }]
}>()
const open = defineModel<boolean>('open', { required: true })

const step = ref<'image' | 'scan' | 'scale' | 'structure'>('image')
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
/** AI 인식이 안 된 이유. 이미지·구조 단계에 보여 준다. */
const scanError = ref('')
/** AI 결과를 받은 뒤의 안내 */
const notice = ref('')
const hint = ref('')
/** 이 이미지로 인식을 마쳐 편집하던 구조가 있다. 이미지 단계로 돌아가도 다시 그 구조로 갈 수 있다. */
const structured = ref(false)
/** 인식을 시작한 단계. 취소·실패하면 여기로 돌아간다. */
let scanFrom: 'image' | 'structure' = 'image'
let controller: AbortController | undefined
const fileId = useId()

const editing = computed(() => (page.rooms.length ? page.floorPlan : undefined))
const title = computed(() => {
  if (step.value === 'scan') return '평면도 인식'
  if (editing.value) return '평면도 수정'
  return { image: '평면도 등록', scale: '기준 길이 맞추기', structure: '방·문·창 확인하기' }[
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
function stopScan() {
  controller?.abort()
  controller = undefined
}
onBeforeUnmount(() => {
  stopScan()
  setImage()
})

watch(
  open,
  async (value) => {
    submitted.value = false
    status.value = 'idle'
    const plan = editing.value
    if (!value) {
      // 닫으면 기다리던 인식을 그만둔다. 다시 열면 고르던 단계로 돌아간다.
      if (step.value === 'scan') {
        stopScan()
        step.value = scanFrom
      }
      return
    }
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
    length.value = ''
    rooms.value = []
    structured.value = false
    scanError.value = ''
    notice.value = ''
  } catch {
    fileError.value = '이미지를 열 수 없어요. 파일이 손상되지 않았는지 확인해 주세요.'
  }
}

/** AI 결과를 편집기에 넣는다. 새 등록이면 AI가 고른 기준선으로 축척을 정하고, 수정이면 지금 축척을 지킨다. */
function apply(layout: ScannedLayout, size: PlanImage) {
  if (!editing.value) {
    const fitted = scaleOf(layout, size) ?? layout.scale.mm / size.width
    const reference = scaleLineOf(layout, size)
    line.value = reference.line
    length.value = reference.length
    scale.value = fitted
  }
  rooms.value = toRooms(layout, size, scale.value)
  scanError.value = rooms.value.length
    ? ''
    : '방을 찾지 못했어요. 직접 방을 그리거나, 알려 줄 점을 적어 다시 인식해 주세요.'
  notice.value = rooms.value.length
    ? `방 ${rooms.value.length}개를 찾았어요. 다르면 직접 고치거나 다시 인식해 주세요.` +
      (editing.value ? '' : ' 크기가 이상하면 ‘이전’에서 기준 길이를 고쳐 주세요.')
    : ''
  structured.value = true
  step.value = 'structure'
}

/**
 * AI에 평면도 인식을 맡긴다. 처음에는 같은 이미지의 이전 결과를 다시 쓰고(토큰 0),
 * 다시 인식(fresh)할 때만 새로 부른다.
 */
async function recognize(fresh = false) {
  submitted.value = true
  const size = image.value
  if (!size || (fresh && [...hint.value.trim()].length > 100)) return
  submitted.value = false
  stopScan()
  controller = new AbortController()
  const { signal } = controller
  scanFrom = step.value === 'structure' ? 'structure' : 'image'
  scanError.value = ''
  notice.value = ''
  step.value = 'scan'
  const projectId = Number(workspaceId)
  try {
    const upload = await resizeImage(size.blob)
    if (signal.aborted) return
    const first = await scan(projectId, upload, {
      fresh,
      hint: fresh ? hint.value : undefined,
      signal,
    })
    // 도면은 답이 길어 사진 분석보다 오래 기다린다. 서버도 5분 넘게 멈춘 작업은 정리한다.
    const result = await waitForJob(first, {
      fetch: (id, abort) => poll(projectId, id, abort),
      signal,
      timeout: 240_000,
    })
    if (signal.aborted) return
    if (result.status === 'FAILED' || !result.layout)
      throw new Error(
        result.error ?? '평면도를 인식하지 못했어요. 잠시 후 다시 시도해 주세요.',
      )
    if (!result.layout.plan)
      throw new Error('평면도로 보이지 않아요. 다른 이미지를 골라 주세요.')
    apply(result.layout, size)
  } catch (cause) {
    if (signal.aborted) return
    scanError.value =
      cause instanceof ApiClientError || cause instanceof Error
        ? cause.message
        : '평면도를 인식하지 못했어요. 잠시 후 다시 시도해 주세요.'
    step.value = scanFrom
  }
}

function cancelScan() {
  stopScan()
  step.value = scanFrom
}

/** 기준 길이를 고친 뒤 구조로 돌아간다. 그려 둔 방도 새 축척에 맞춘다. */
function next() {
  submitted.value = true
  if (!measured.value) return
  if (rooms.value.length && measured.value !== scale.value)
    rooms.value = rescaleRooms(rooms.value, measured.value / scale.value)
  scale.value = measured.value
  step.value = 'structure'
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
      <UiAlert v-else-if="scanError" variant="danger">{{ scanError }}</UiAlert>
      <p v-if="image" class="text-gray500-small">
        AI가 방·문·창을 읽어 바로 2D·3D로 만들어요. 결과는 직접 고치거나 다시 인식할 수 있어요.
      </p>
      <img
        v-if="image"
        :src="image.url"
        alt="선택한 평면도"
        class="max-h-64 w-full rounded-input border border-gray200 object-contain"
      />
    </div>

    <div
      v-else-if="step === 'scan'"
      role="status"
      class="flex flex-col items-center gap-3 py-16 text-center"
    >
      <LoaderCircle class="size-8 animate-spin text-evergreen" aria-hidden="true" />
      <p class="text-gray700-sub">AI가 평면도를 읽고 있어요…</p>
      <p class="text-gray500-small">보통 10~40초 걸려요. 같은 이미지는 바로 끝나요.</p>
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
      <UiAlert v-if="scanError" variant="danger" class="mb-4">{{ scanError }}</UiAlert>
      <UiAlert v-else-if="notice" class="mb-4">{{ notice }}</UiAlert>
      <RescanBar v-if="image" v-model:hint="hint" class="mb-4" @rescan="recognize(true)" />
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
      <UiButton v-if="step === 'scan'" variant="ghost" @click="cancelScan">인식 취소</UiButton>
      <template v-else-if="step === 'image'">
        <UiButton variant="ghost" @click="open = false">취소</UiButton>
        <UiButton v-if="structured" variant="outline" @click="step = 'structure'">
          편집하던 구조로
        </UiButton>
        <UiButton @click="recognize()">AI로 인식하기</UiButton>
      </template>
      <template v-else>
        <UiButton v-if="!editing" variant="ghost" @click="back">이전</UiButton>
        <UiButton v-else variant="ghost" @click="open = false">취소</UiButton>
        <UiButton v-if="step === 'scale'" @click="next">다음</UiButton>
        <UiButton v-else :loading="status === 'busy'" @click="complete">
          {{ editing ? '수정한 구조 적용하기' : '3D 공간 만들기' }}
        </UiButton>
      </template>
    </template>
  </UiModal>
</template>
