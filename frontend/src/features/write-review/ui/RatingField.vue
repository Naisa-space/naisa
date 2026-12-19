<script setup lang="ts">
import { Star } from '@lucide/vue'
import { useId } from 'vue'

import { ratingLabels } from '@/entities/company-review'

/** 1~5점 고르기. 별 모양의 라디오라 방향키로도 고를 수 있다. */
defineProps<{ error?: string }>()
const model = defineModel<number | null>({ required: true })
const name = useId()
</script>

<template>
  <fieldset :aria-describedby="`${name}-message`">
    <legend class="text-gray700-label">평점</legend>
    <div class="mt-1 flex items-center gap-1">
      <label
        v-for="step in 5" :key="step"
        class="cursor-pointer rounded-input p-1 has-focus-visible:outline-2 has-focus-visible:outline-evergreen"
      >
        <input v-model="model" type="radio" class="sr-only" :name="name" :value="step" :aria-label="`${step}점 ${ratingLabels[step]}`" />
        <Star class="size-8" aria-hidden="true" :class="model !== null && step <= model ? 'fill-evergreen text-evergreen' : 'text-gray500'" />
      </label>
    </div>
    <p v-if="error" :id="`${name}-message`" class="text-xs text-red600-error">{{ error }}</p>
    <p v-else :id="`${name}-message`" class="text-gray500-small">{{ model === null ? '별을 눌러 평점을 골라 주세요.' : `${model}점 · ${ratingLabels[model]}` }}</p>
  </fieldset>
</template>
