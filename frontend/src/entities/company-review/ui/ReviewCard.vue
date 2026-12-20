<script setup lang="ts">
import { formatDateTime } from '@/entities/partner'

import type { CompanyReview } from '../model/types'
import RatingStars from './RatingStars.vue'

/** 리뷰 한 건. 본문과 업체 답변은 글자 그대로(줄바꿈만 살려) 보여 준다. 동작은 actions 슬롯으로 받는다. */
defineProps<{ review: CompanyReview }>()
</script>

<template>
  <article class="card-white-base p-5" aria-label="리뷰" :data-testid="`review-${review.id}`">
    <header class="flex flex-wrap items-center justify-between gap-2">
      <RatingStars :rating="review.rating" />
      <p class="text-gray500-small">
        <time :datetime="`${review.createdAt}Z`">{{ formatDateTime(review.createdAt) }}</time>
        <template v-if="review.updatedAt"> · 수정됨</template>
      </p>
    </header>
    <p class="mt-3 text-gray700-psm break-words whitespace-pre-wrap" data-testid="review-content">{{ review.content }}</p>
    <section v-if="review.answer" class="mt-4 rounded-input bg-gray100 p-4" aria-label="업체 답변" data-testid="review-answer">
      <p class="flex flex-wrap justify-between gap-2">
        <strong class="text-black-h4">업체 답변</strong>
        <span class="text-gray500-small">
          <time :datetime="`${review.answer.answeredAt}Z`">{{ formatDateTime(review.answer.answeredAt) }}</time>
          <template v-if="review.answer.updatedAt"> · 수정됨</template>
        </span>
      </p>
      <p class="mt-2 text-gray700-psm break-words whitespace-pre-wrap">{{ review.answer.content }}</p>
    </section>
    <slot name="actions" />
  </article>
</template>
