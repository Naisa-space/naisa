<script setup lang="ts">
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { useId } from 'vue'

import { ADMIN_REASON_MAX, hideReview, type ModeratedReview } from '@/entities/admin'

import { type AdminActionLock, useAdminAction } from '../model/useAdminAction'

/** 리뷰 숨김 확인. 원본은 남지만 되돌리는 기능이 없어 영향을 먼저 알린다. */
const props = defineProps<{ reviewId: number; lock: AdminActionLock }>()
const emit = defineEmits<{ hidden: [review: ModeratedReview]; stale: [message: string] }>()
const reasonId = useId()
const { open, reason, error, start, submit } = useAdminAction(
  props.lock,
  (text) => hideReview(props.reviewId, text),
  (review) => emit('hidden', review),
  (message) => emit('stale', message),
)
</script>

<template>
  <UiButton variant="dangerline" :disabled="lock.busy" @click="start">리뷰 숨기기</UiButton>
  <UiModal v-model:open="open" title="리뷰 숨김" persistent>
    <p class="text-gray700-sub">이 리뷰를 숨길까요?</p>
    <ul class="mt-2 list-disc pl-5 text-gray700-psm">
      <li>업체 프로필과 견적 비교에서 사라지고 평점에서도 빠져요.</li>
      <li>작성자는 리뷰를 볼 수 있지만 고치거나 지울 수 없어요.</li>
      <li>원본과 처리 이력은 남아요. 숨김을 되돌리는 기능은 없어요.</li>
    </ul>
    <div class="mt-4 flex flex-col gap-1">
      <label :for="reasonId" class="text-gray700-label">숨김 사유</label>
      <textarea :id="reasonId" v-model="reason" class="input-white-base min-h-24" :maxlength="ADMIN_REASON_MAX" :disabled="lock.busy" />
    </div>
    <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="lock.busy" @click="open = false">취소</UiButton>
      <UiButton variant="danger" :loading="lock.busy" loading-text="숨기는 중…" @click="submit">숨기기</UiButton>
    </template>
  </UiModal>
</template>
