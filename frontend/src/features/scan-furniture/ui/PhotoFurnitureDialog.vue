<script setup lang="ts">
import { Camera } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiModal, UiSelect, UiTooltip } from '@naisa/ui'
import { computed, onBeforeUnmount, ref, watch } from 'vue'

import {
  type CatalogItem,
  FURNITURE_CATALOG,
  FURNITURE_TONE_IDS,
  type FurnitureKind,
  type FurnitureTone,
} from '@/entities/workspace'
import { FURNITURE_TONES } from '@/entities/workspace/scene'
import { ApiClientError } from '@/shared/api'
import { resizeImage } from '@/shared/lib/resizeImage'
import { waitForJob } from '@/shared/lib/waitForJob'

import { fetchScan, type FurnitureSpec, requestScan } from '../api/furnitureScanApi'

export type ScannedFurniture = CatalogItem & { tone: FurnitureTone }

const {
  projectId,
  scan = requestScan,
  poll = fetchScan,
} = defineProps<{
  projectId: number
  /** 스토리와 테스트에서 서버 대신 쓴다. */
  scan?: typeof requestScan
  poll?: typeof fetchScan
}>()
const emit = defineEmits<{ add: [item: ScannedFurniture] }>()
const open = defineModel<boolean>('open', { required: true })

type Step = 'pick' | 'working' | 'review'
const step = ref<Step>('pick')
const preview = ref('')
const error = ref('')
const notice = ref('')
const draft = ref<{
  kind: FurnitureKind
  width: number
  depth: number
  height: number
  tone: FurnitureTone
}>()
const confidence = ref<FurnitureSpec['confidence']>('high')
let controller: AbortController | undefined

const kindName = (kind: FurnitureKind) =>
  FURNITURE_CATALOG.find((item) => item.kind === kind)?.name ?? kind
const confidenceLabel = { high: '확실해요', medium: '확인해 주세요', low: '잘 모르겠어요' } as const
const valid = computed(() => {
  const value = draft.value
  return (
    !!value &&
    [value.width, value.depth].every(
      (side) => Number.isInteger(side) && side >= 100 && side <= 4000,
    ) &&
    Number.isInteger(value.height) &&
    value.height >= 5 &&
    value.height <= 2500
  )
})

function reset() {
  controller?.abort()
  controller = undefined
  if (preview.value) URL.revokeObjectURL(preview.value)
  preview.value = ''
  error.value = ''
  notice.value = ''
  draft.value = undefined
  step.value = 'pick'
}
watch(open, (value) => !value && reset())
onBeforeUnmount(reset)

async function choose(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  reset()
  preview.value = URL.createObjectURL(file)
  step.value = 'working'
  controller = new AbortController()
  const { signal } = controller
  try {
    const photo = await resizeImage(file)
    // 줄이는 사이 닫았으면 올리지 않는다(한도를 쓰지 않게).
    if (signal.aborted) return
    const first = await scan(projectId, photo, signal)
    const result = await waitForJob(first, {
      fetch: (id, abort) => poll(projectId, id, abort),
      signal,
    })
    if (signal.aborted) return
    if (result.status === 'FAILED' || !result.spec) {
      error.value = result.error ?? '사진을 분석하지 못했어요. 다시 시도해 주세요.'
      step.value = 'pick'
      return
    }
    const { spec } = result
    draft.value = {
      kind: spec.kind,
      width: spec.width,
      depth: spec.depth,
      height: spec.height,
      tone: spec.tone,
    }
    confidence.value = spec.confidence
    notice.value = spec.furniture
      ? ''
      : '사진에서 가구를 찾지 못해 상자로 채웠어요. 종류와 치수를 직접 골라 주세요.'
    step.value = 'review'
  } catch (cause) {
    if (signal.aborted) return
    error.value =
      cause instanceof ApiClientError || cause instanceof Error
        ? cause.message
        : '사진을 분석하지 못했어요. 다시 시도해 주세요.'
    step.value = 'pick'
  }
}

function add() {
  if (!draft.value || !valid.value) return
  emit('add', { ...draft.value, name: kindName(draft.value.kind) })
  open.value = false
}
</script>

<template>
  <UiModal v-model:open="open" title="사진으로 가구 추가">
    <div class="flex flex-col gap-4">
      <div v-if="preview" class="flex justify-center rounded-input bg-gray100 p-2">
        <img :src="preview" alt="고른 가구 사진" class="max-h-48 rounded-input object-contain" />
      </div>

      <template v-if="step === 'pick'">
        <p class="text-gray700-sub">
          가구 하나가 잘 보이게 찍은 사진을 골라 주세요. AI가 종류·치수·색을 읽어 같은 디자인의 3D
          가구로 만들어요. 사진은 분석에만 쓰고 저장하지 않아요.
        </p>
        <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
        <label
          class="flex h-24 cursor-pointer flex-col items-center justify-center gap-1 rounded-input border border-dashed border-gray300 text-gray700 focus-within:outline-2 focus-within:outline-evergreen"
        >
          <Camera class="size-5" aria-hidden="true" />
          <span class="font-semibold">사진 고르기</span>
          <input
            type="file"
            accept="image/jpeg,image/png"
            class="sr-only"
            aria-label="가구 사진 고르기"
            @change="choose"
          />
        </label>
      </template>

      <p v-else-if="step === 'working'" class="text-gray700-sub" role="status">
        사진을 읽고 있어요. 보통 몇 초 걸려요…
      </p>

      <form v-else-if="draft" class="flex flex-col gap-3" novalidate @submit.prevent="add">
        <div class="flex items-center gap-2">
          <span class="font-semibold">AI가 읽은 결과</span>
          <UiBadge :variant="confidence === 'high' ? 'confirmed' : 'neutral'">
            {{ confidenceLabel[confidence] }}
          </UiBadge>
        </div>
        <UiAlert v-if="notice" variant="warning">{{ notice }}</UiAlert>
        <label class="flex flex-col gap-1">
          <span class="text-gray700-label">종류</span>
          <UiSelect
            v-model="draft.kind"
            :options="FURNITURE_CATALOG.map((item) => ({ value: item.kind, label: item.name }))"
          />
        </label>
        <div class="grid grid-cols-3 gap-2">
          <label
            v-for="side in ['width', 'depth', 'height'] as const"
            :key="side"
            class="flex flex-col gap-1"
          >
            <span class="text-gray700-label"
              >{{ { width: '폭', depth: '깊이', height: '높이' }[side] }}(mm)</span
            >
            <input v-model.number="draft[side]" type="number" step="10" class="input-white-base" />
          </label>
        </div>
        <fieldset class="flex flex-col gap-1">
          <legend class="text-gray700-label">색</legend>
          <div class="flex flex-wrap gap-2">
            <UiTooltip
              v-for="tone in FURNITURE_TONE_IDS"
              :key="tone"
              :text="FURNITURE_TONES[tone].label"
            >
              <label class="cursor-pointer">
                <input
                  v-model="draft.tone"
                  type="radio"
                  :value="tone"
                  class="peer sr-only"
                  :aria-label="FURNITURE_TONES[tone].label"
                />
                <span
                  class="block size-7 rounded-full border border-gray300 peer-checked:ring-2 peer-checked:ring-evergreen peer-checked:ring-offset-2 peer-focus-visible:outline-2"
                  :style="{ backgroundColor: FURNITURE_TONES[tone].color }"
                  aria-hidden="true"
                />
              </label>
            </UiTooltip>
          </div>
        </fieldset>
        <p v-if="!valid" class="text-red600-error" role="alert">
          폭·깊이는 100~4,000mm, 높이는 5~2,500mm 사이 정수로 적어 주세요.
        </p>
      </form>
    </div>

    <template v-if="step === 'review'" #actions>
      <UiButton variant="ghost" @click="reset">다른 사진</UiButton>
      <UiButton :disabled="!valid" @click="add">배치에 추가</UiButton>
    </template>
  </UiModal>
</template>
