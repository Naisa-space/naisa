<script setup lang="ts">
import { UiAlert, UiButton } from '@naisa/ui'
import { computed, ref } from 'vue'

import {
  type CompanyReview,
  isStaleReviewError,
  reviewErrorMessage,
  ReviewTextarea,
  updateReview,
  writeReview,
} from '@/entities/company-review'

import RatingField from './RatingField.vue'

/** 리뷰 작성과 수정. review가 있으면 수정이다. 다른 탭에서 먼저 바뀌었으면 stale로 알린다. */
const props = defineProps<{ projectId: number; matchId: number; review?: CompanyReview }>()
const emit = defineEmits<{ saved: []; stale: [message: string]; cancel: [] }>()
const rating = ref<number | null>(props.review?.rating ?? null)
const content = ref(props.review?.content ?? '')
const submitted = ref(false)
const busy = ref(false)
const error = ref('')
const ratingError = computed(() => (submitted.value && rating.value === null ? '평점을 골라 주세요.' : ''))
const contentError = computed(() => (submitted.value && !content.value.trim() ? '리뷰 내용을 입력해 주세요.' : ''))

async function save(): Promise<void> {
  submitted.value = true
  if (busy.value || rating.value === null || contentError.value) return
  busy.value = true
  error.value = ''
  const input = { rating: rating.value, content: content.value.trim() }
  try {
    await (props.review ? updateReview(props.review.id, input) : writeReview(props.projectId, props.matchId, input))
    emit('saved')
  } catch (cause) {
    if (isStaleReviewError(cause)) emit('stale', reviewErrorMessage(cause))
    else error.value = reviewErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="card-white-base grid gap-5 p-5" novalidate :aria-label="review ? '리뷰 수정' : '리뷰 작성'" @submit.prevent="save">
    <RatingField v-model="rating" :error="ratingError" />
    <ReviewTextarea v-model="content" label="리뷰 내용" :error="contentError" placeholder="시간 약속, 포장, 응대는 어땠나요?" />
    <p class="text-gray500-small">리뷰는 업체 프로필에 공개돼요. 이름·연락처·주소는 보이지 않으니 내용에도 적지 말아 주세요.</p>
    <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
    <div class="flex justify-end gap-2">
      <UiButton v-if="review" variant="ghost" :disabled="busy" @click="emit('cancel')">취소</UiButton>
      <UiButton type="submit" :loading="busy" loading-text="저장 중…">{{ review ? '수정 저장하기' : '리뷰 등록하기' }}</UiButton>
    </div>
  </form>
</template>
