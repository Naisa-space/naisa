<script setup lang="ts">
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { ref, watch } from 'vue'

import { deleteReview, isStaleReviewError, reviewErrorMessage } from '@/entities/company-review'

const props = defineProps<{ reviewId: number }>()
const emit = defineEmits<{ deleted: []; stale: [message: string] }>()
const open = ref(false)
const busy = ref(false)
const error = ref('')
// Esc로 처리 중에 닫히면 결과를 놓치므로 다시 연다.
watch(open, (opened) => {
  if (opened) error.value = ''
  else if (busy.value) open.value = true
})

async function remove(): Promise<void> {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await deleteReview(props.reviewId)
    busy.value = false
    open.value = false
    emit('deleted')
  } catch (cause) {
    busy.value = false
    if (!isStaleReviewError(cause)) {
      error.value = reviewErrorMessage(cause)
      return
    }
    open.value = false
    emit('stale', reviewErrorMessage(cause))
  }
}
</script>

<template>
  <UiButton size="sm" variant="dangerline" @click="open = true">삭제</UiButton>
  <UiModal v-model:open="open" title="리뷰 삭제" persistent>
    <p class="text-gray700-sub">리뷰와 업체 답변이 함께 지워지고 되돌릴 수 없어요. 같은 이사에 새 리뷰를 다시 쓸 수 있어요.</p>
    <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
    <div class="mt-6 flex justify-end gap-2">
      <UiButton variant="ghost" :disabled="busy" @click="open = false">닫기</UiButton>
      <UiButton variant="danger" :loading="busy" loading-text="삭제 중…" @click="remove">삭제하기</UiButton>
    </div>
  </UiModal>
</template>
