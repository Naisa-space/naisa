<script setup lang="ts">
import { ref } from 'vue'

import {
  isStaleInventoryError,
  type MovingItem,
  movingErrorMessage,
  setMovingItemIncluded,
  useMovingInventoryStore,
} from '@/entities/moving-inventory'

/** 품목을 목록에 남긴 채 이사 대상에 넣거나 뺀다. 부피 합계는 서버가 다시 계산해 돌려준다. */
const { projectId, item } = defineProps<{ projectId: number; item: MovingItem }>()
const emit = defineEmits<{ failed: [message: string] }>()
const store = useMovingInventoryStore()
const busy = ref(false)

async function toggle(): Promise<void> {
  if (busy.value) return
  busy.value = true
  try {
    store.apply(await setMovingItemIncluded(projectId, item.id, !item.included))
  } catch (error) {
    if (isStaleInventoryError(error)) void store.load(projectId)
    emit('failed', movingErrorMessage(error))
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <button
    type="button"
    role="switch"
    :aria-checked="item.included"
    :aria-label="`${item.name} 이사 대상 포함`"
    :disabled="busy"
    class="inline-flex items-center gap-2 rounded-button px-2 py-1 text-xs font-medium text-gray700 hover:bg-gray100 disabled:cursor-wait disabled:opacity-60"
    @click="toggle"
  >
    <span
      class="relative inline-flex h-5 w-9 shrink-0 rounded-full transition-colors"
      :class="item.included ? 'bg-evergreen' : 'bg-gray300'"
      aria-hidden="true"
    >
      <span
        class="absolute top-0.5 size-4 rounded-full bg-white shadow-card transition-transform"
        :class="item.included ? 'translate-x-4.5' : 'translate-x-0.5'"
      />
    </span>
    {{ item.included ? '포함' : '제외' }}
  </button>
</template>
