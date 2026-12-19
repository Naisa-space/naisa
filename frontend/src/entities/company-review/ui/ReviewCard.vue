<script setup lang="ts">
import { formatDateTime } from '@/entities/partner'

import type { CompanyReview } from '../model/types'
import RatingStars from './RatingStars.vue'

/** 리뷰 한 건. 본문은 글자 그대로(줄바꿈만 살려) 보여 준다. 동작은 actions 슬롯으로 받는다. */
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
    <slot name="actions" />
  </article>
</template>
