<script setup lang="ts">
import { Star } from '@lucide/vue'

import { ratingText } from '../lib/reviewText'
import type { CompanyRating } from '../model/types'

/** 업체의 평균 평점과 리뷰 수. 리뷰가 없으면 `평점 없음`이다. */
defineProps<{ company: CompanyRating }>()
</script>

<template>
  <span class="inline-flex items-center gap-1" data-testid="rating-summary">
    <Star v-if="company.rating !== null" class="size-4 fill-evergreen text-evergreen" aria-hidden="true" />
    {{ ratingText(company) }}
  </span>
</template>
