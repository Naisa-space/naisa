<script setup lang="ts">
import { UiAlert, UiButton, UiModal, UiSegmentedControl, UiTextField } from '@naisa/ui'
import { computed, nextTick, ref, useId, useTemplateRef, watch } from 'vue'

import {
  createMovingItem,
  isStaleInventoryError,
  type MovingItem,
  type MovingItemKind,
  type MovingRoomGroup,
  movingErrorMessage,
  movingKindLabels,
  updateMovingItem,
  useMovingInventoryStore,
} from '@/entities/moving-inventory'

import {
  emptyItemForm,
  itemFormOf,
  MAX_QUANTITY,
  type MovingItemForm,
  type MovingItemFormErrors,
  toItemRequest,
} from '../model/itemForm'

/** item이 없으면 박스·기타 추가, 있으면 수정. 치수는 mm로 입력하고 비워 두면 미산정이다. */
const props = defineProps<{
  projectId: number
  rooms: MovingRoomGroup[]
  item?: MovingItem | null
  /** 미산정 품목에서 열면 치수 칸에 바로 커서를 둔다. */
  focus?: 'dimensions'
}>()
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ done: [message: string]; failed: [message: string] }>()
const store = useMovingInventoryStore()

const form = ref<MovingItemForm>(emptyItemForm())
const errors = ref<MovingItemFormErrors>({})
const errorMessage = ref('')
const busy = ref(false)
const formEl = useTemplateRef<HTMLFormElement>('formEl')
const roomSelectId = useId()

const editing = computed(() => !!props.item)
const owned = computed(() => props.item?.source === 'OWNED_FURNITURE')
const manualKinds: { value: MovingItemKind; label: string }[] = [
  { value: 'BOX', label: movingKindLabels.BOX },
  { value: 'OTHER', label: movingKindLabels.OTHER },
]
/** 지금 워크스페이스의 방과, 수정 중인 품목이 가진 예전 방 스냅샷 */
const roomOptions = computed(() =>
  props.rooms.filter(
    (room) => !room.unclassified && (room.available || room.roomId === props.item?.roomId),
  ),
)

watch(
  open,
  async (isOpen) => {
    if (!isOpen) return
    form.value = props.item ? itemFormOf(props.item) : emptyItemForm()
    errors.value = {}
    errorMessage.value = ''
    if (props.focus === 'dimensions') {
      await nextTick()
      formEl.value?.querySelector<HTMLInputElement>('input[name="widthMm"]')?.focus()
    }
  },
  { immediate: true },
)

async function submit(): Promise<void> {
  if (busy.value) return
  const result = toItemRequest(form.value)
  if (result.errors) {
    errors.value = result.errors
    errorMessage.value = ''
    return
  }
  errors.value = {}
  busy.value = true
  try {
    const next = props.item
      ? await updateMovingItem(props.projectId, props.item.id, result.request)
      : await createMovingItem(props.projectId, result.request)
    store.apply(next)
    open.value = false
    emit('done', props.item ? `‘${result.request.name}’ 정보를 저장했어요.` : `‘${result.request.name}’을(를) 추가했어요.`)
  } catch (error) {
    if (isStaleInventoryError(error)) {
      void store.load(props.projectId)
      open.value = false
      emit('failed', movingErrorMessage(error))
      return
    }
    errorMessage.value = movingErrorMessage(error)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <UiModal v-model:open="open" :title="editing ? '이삿짐 수정' : '박스·기타 짐 추가'" persistent>
    <form id="moving-item-form" ref="formEl" class="grid gap-4" novalidate @submit.prevent="submit">
      <UiSegmentedControl v-if="!owned" v-model="form.kind" label="종류" :options="manualKinds" />
      <p v-else class="text-gray700-psm">
        종류: 가구 <span class="text-gray500-small">(워크스페이스 보유 가구에서 가져옴)</span>
      </p>

      <UiTextField v-model="form.name" label="이름" maxlength="100" required :error="errors.name" />

      <div class="flex min-w-0 flex-col gap-1">
        <label :for="roomSelectId" class="text-gray700-label">방</label>
        <select :id="roomSelectId" v-model="form.roomId" class="input-white-base">
          <option value="">미분류</option>
          <option v-for="room in roomOptions" :key="room.roomKey" :value="room.roomId">
            {{ room.roomName }}{{ room.available ? '' : ' (지금 배치에 없는 방)' }}
          </option>
        </select>
      </div>

      <UiTextField
        v-model="form.quantity"
        label="수량"
        type="number"
        inputmode="numeric"
        min="1"
        :max="MAX_QUANTITY"
        step="1"
        required
        :error="errors.quantity"
      />

      <fieldset class="grid gap-2">
        <legend class="text-gray700-label">치수 (선택, mm)</legend>
        <p class="text-gray500-small">세 치수를 모두 입력해야 예상 부피를 계산해요. 비워 두면 ‘미산정’으로 표시돼요.</p>
        <div class="grid gap-3 sm:grid-cols-3">
          <UiTextField
            v-model="form.widthMm" label="가로" name="widthMm" type="number" inputmode="decimal"
            min="0" step="any" :error="errors.widthMm"
          />
          <UiTextField
            v-model="form.depthMm" label="깊이" name="depthMm" type="number" inputmode="decimal"
            min="0" step="any" :error="errors.depthMm"
          />
          <UiTextField
            v-model="form.heightMm" label="높이" name="heightMm" type="number" inputmode="decimal"
            min="0" step="any" :error="errors.heightMm"
          />
        </div>
      </fieldset>
    </form>
    <UiAlert v-if="errorMessage" variant="danger" class="mt-4">{{ errorMessage }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="busy" @click="open = false">취소</UiButton>
      <UiButton :loading="busy" loading-text="저장 중…" @click="submit">
        {{ editing ? '저장하기' : '추가하기' }}
      </UiButton>
    </template>
  </UiModal>
</template>
