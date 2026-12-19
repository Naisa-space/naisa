<script setup lang="ts">
import { useId } from 'vue'

import { REVIEW_MAX_LENGTH } from '../lib/reviewText'

/** 리뷰와 답변이 함께 쓰는 본문 입력칸 */
defineProps<{ label: string; error?: string; placeholder?: string }>()
const model = defineModel<string>({ required: true })
const id = useId()
</script>

<template>
  <div class="grid gap-1">
    <label :for="id" class="text-gray700-label">{{ label }}</label>
    <textarea
      :id="id" v-model="model" class="input-white-base min-h-28" :maxlength="REVIEW_MAX_LENGTH" :placeholder="placeholder"
      :aria-invalid="!!error" :aria-describedby="`${id}-message`"
    />
    <p v-if="error" :id="`${id}-message`" class="text-xs text-red600-error">{{ error }}</p>
    <p v-else :id="`${id}-message`" class="text-gray500-small">{{ model.length }} / {{ REVIEW_MAX_LENGTH }}자</p>
  </div>
</template>
