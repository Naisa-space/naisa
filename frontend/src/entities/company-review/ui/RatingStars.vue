<script setup lang="ts">
import { Star } from '@lucide/vue'

/** 리뷰 한 건의 평점. 별은 장식이고 화면 낭독기에는 숫자로 읽힌다. */
defineProps<{ rating: number }>()
</script>

<template>
  <span class="inline-flex items-center gap-0.5">
    <span class="sr-only">5점 만점에 {{ rating }}점</span>
    <Star
      v-for="step in 5" :key="step" class="size-4" aria-hidden="true"
      :class="step <= rating ? 'fill-evergreen text-evergreen' : 'text-gray200'"
    />
  </span>
</template>
