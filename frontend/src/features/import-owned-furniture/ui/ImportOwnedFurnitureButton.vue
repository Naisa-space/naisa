<script setup lang="ts">
import { Download } from '@lucide/vue'
import { UiButton } from '@naisa/ui'
import { ref } from 'vue'

import {
  importOwnedFurniture,
  isStaleInventoryError,
  movingErrorMessage,
  useMovingInventoryStore,
} from '@/entities/moving-inventory'

const { projectId, variant = 'primary' } = defineProps<{
  projectId: number
  variant?: 'primary' | 'outline'
}>()
const emit = defineEmits<{ done: [message: string]; failed: [message: string] }>()
const store = useMovingInventoryStore()
const busy = ref(false)

/** 이미 가져온 가구·수정값·제외 상태와 삭제한 품목은 서버가 그대로 둔다. */
async function run(): Promise<void> {
  if (busy.value) return
  busy.value = true
  try {
    const result = await importOwnedFurniture(projectId)
    store.apply(result.inventory)
    emit('done', result.createdCount > 0
      ? `보유 가구 ${result.createdCount}개를 이삿짐 목록에 추가했어요.`
      : '새로 가져올 보유 가구가 없어요. 이미 가져왔거나 삭제한 가구는 다시 추가하지 않아요.')
  } catch (error) {
    if (isStaleInventoryError(error)) void store.load(projectId)
    emit('failed', movingErrorMessage(error))
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <UiButton :variant="variant" :loading="busy" loading-text="가져오는 중…" @click="run">
    <Download class="size-4" aria-hidden="true" />
    보유 가구 가져오기
  </UiButton>
</template>
