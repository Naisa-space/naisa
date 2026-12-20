<script setup lang="ts">
import { UiAlert, UiButton } from '@naisa/ui'
import { computed, ref } from 'vue'

import { answerReview, type CompanyReview, isStaleReviewError, reviewErrorMessage, ReviewTextarea } from '@/entities/company-review'

/** 받은 리뷰에 답변을 쓰거나 고친다. 그 사이 리뷰가 지워졌으면 stale로 알린다. */
const props = defineProps<{ review: CompanyReview }>()
const emit = defineEmits<{ answered: [review: CompanyReview]; stale: [message: string] }>()
const editing = ref(false)
const content = ref('')
const submitted = ref(false)
const busy = ref(false)
const error = ref('')
const contentError = computed(() => (submitted.value && !content.value.trim() ? '답변을 입력해 주세요.' : ''))

function start(): void {
  content.value = props.review.answer?.content ?? ''
  submitted.value = false
  error.value = ''
  editing.value = true
}

async function save(): Promise<void> {
  submitted.value = true
  if (busy.value || contentError.value) return
  busy.value = true
  error.value = ''
  try {
    const answered = await answerReview(props.review.id, content.value.trim())
    editing.value = false
    emit('answered', answered)
  } catch (cause) {
    if (isStaleReviewError(cause)) emit('stale', reviewErrorMessage(cause))
    else error.value = reviewErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div v-if="!editing" class="mt-4 flex justify-end">
    <UiButton size="sm" variant="outline" @click="start">{{ review.answer ? '답변 수정' : '답변 쓰기' }}</UiButton>
  </div>
  <form v-else class="mt-4" novalidate aria-label="업체 답변 작성" @submit.prevent="save">
    <!-- 보낸 뒤에 고친 내용이 사라지지 않도록 저장하는 동안 입력도 잠근다. -->
    <fieldset class="grid min-w-0 gap-3" :disabled="busy">
      <ReviewTextarea v-model="content" label="답변" :error="contentError" />
      <p class="text-gray500-small">답변은 업체 프로필에 공개돼요. 고객의 이름·연락처·주소는 적지 말아 주세요.</p>
      <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
      <div class="flex justify-end gap-2">
        <UiButton size="sm" variant="ghost" :disabled="busy" @click="editing = false">취소</UiButton>
        <UiButton size="sm" type="submit" :loading="busy" loading-text="저장 중…">답변 저장하기</UiButton>
      </div>
    </fieldset>
  </form>
</template>
