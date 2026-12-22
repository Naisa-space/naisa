<script setup lang="ts">
import { Sparkles } from '@lucide/vue'
import { UiButton } from '@naisa/ui'

export interface ChatSuggestionItem {
  /** 추천 요약. 형식이 틀린 추천이면 빈 문자열이다. */
  summary: string
  /** 미리보기를 열지 못한 이유 */
  error?: string
}

/** 한 답변에 온 배치 추천들. 추천마다 따로 미리볼 수 있다. */
const { suggestions } = defineProps<{ suggestions: ChatSuggestionItem[] }>()
const emit = defineEmits<{ preview: [index: number] }>()

const label = (index: number) =>
  suggestions.length === 1 ? '편집 화면에서 미리보기' : `추천 ${index + 1} 미리보기`
</script>

<template>
  <ul class="mt-3 flex flex-col gap-2 whitespace-normal" aria-label="배치 추천">
    <li
      v-for="(item, index) in suggestions"
      :key="index"
      class="flex flex-col gap-2 rounded-xl border border-green50 bg-white p-3"
    >
      <p class="flex items-center gap-1.5 text-xs font-semibold text-evergreen">
        <Sparkles class="size-3.5" aria-hidden="true" />
        {{ suggestions.length > 1 ? `배치 추천 ${index + 1}` : 'AI 배치 추천' }}
      </p>
      <p v-if="suggestions.length > 1 && item.summary" class="text-gray500-small">
        {{ item.summary }}
      </p>
      <UiButton size="sm" variant="outline" class="w-full" @click="emit('preview', index)">
        {{ label(index) }}
      </UiButton>
      <p v-if="item.error" class="text-red600-error" role="alert">{{ item.error }}</p>
    </li>
  </ul>
</template>
