<script setup lang="ts">
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { ref, watch } from 'vue'

import {
  deleteMovingItem,
  isStaleInventoryError,
  type MovingItem,
  movingErrorMessage,
  useMovingInventoryStore,
} from '@/entities/moving-inventory'

const props = defineProps<{ projectId: number; item: MovingItem | null }>()
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ done: [message: string]; failed: [message: string] }>()
const store = useMovingInventoryStore()
const busy = ref(false)
const errorMessage = ref('')

watch(open, (isOpen) => isOpen && (errorMessage.value = ''))

async function remove(): Promise<void> {
  const item = props.item
  if (busy.value || !item) return
  busy.value = true
  try {
    store.apply(await deleteMovingItem(props.projectId, item.id))
    open.value = false
    emit('done', `‘${item.name}’을(를) 목록에서 삭제했어요.`)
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
  <UiModal v-model:open="open" title="이삿짐 삭제">
    <p class="text-gray700-sub">‘{{ item?.name }}’을(를) 이삿짐 목록에서 삭제할까요?</p>
    <UiAlert v-if="item?.source === 'OWNED_FURNITURE'" variant="warning" class="mt-4">
      보유 가구에서 가져온 품목은 삭제하면 다시 가져와도 복원되지 않아요. 이번 이사에서만 빼려면 삭제 대신 ‘제외’를 사용하세요.
    </UiAlert>
    <UiAlert v-if="errorMessage" variant="danger" class="mt-4">{{ errorMessage }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="busy" @click="open = false">취소</UiButton>
      <UiButton variant="danger" :loading="busy" loading-text="삭제 중…" @click="remove">삭제하기</UiButton>
    </template>
  </UiModal>
</template>
