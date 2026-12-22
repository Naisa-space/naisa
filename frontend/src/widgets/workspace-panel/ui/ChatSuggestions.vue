<script setup lang="ts">
import { CircleCheck, Sparkles } from '@lucide/vue'
import { UiButton } from '@naisa/ui'

export interface ChatSuggestionItem {
  /** 추천 요약. 형식이 틀린 추천이면 빈 문자열이다. */
  summary: string
  /** 미리보기나 페이지 만들기를 하지 못한 이유 */
  error?: string
  /** 이 추천으로 새 페이지를 만들었으면 true */
  created?: boolean
}

/**
 * 한 답변에 온 배치 추천들. 추천마다 미리보거나, 허용하면 바로 새 페이지(추천안)로 만든다.
 * 원래 페이지는 바꾸지 않는다.
 */
const { suggestions, canCreate = true } = defineProps<{
  suggestions: ChatSuggestionItem[]
  /** 보기 권한이면 페이지를 만들 수 없다. */
  canCreate?: boolean
}>()
const emit = defineEmits<{ preview: [index: number]; create: [index: number] }>()
/** 추천이 여럿이면 어느 추천의 단추인지 이름에 번호를 붙인다. 하나면 요약은 답변 본문에 있다. */
const prefix = (index: number) => (suggestions.length > 1 ? `추천 ${index + 1} ` : '')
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
      <p v-if="suggestions.length > 1 && item.summary" class="text-gray700-psm">{{ item.summary }}</p>
      <p v-if="item.created" class="flex items-center gap-1 text-sm font-semibold text-evergreen" role="status">
        <CircleCheck class="size-4" aria-hidden="true" /> 새 페이지로 만들었어요. 원래 페이지는 그대로예요.
      </p>
      <template v-else>
        <p v-if="canCreate" class="text-gray500-small">
          허용하면 원래 페이지는 두고 이 배치로 새 페이지를 만들어요.
        </p>
        <div class="flex gap-2">
          <UiButton
            size="sm"
            variant="outline"
            class="flex-1"
            :aria-label="`${prefix(index)}미리보기`"
            @click="emit('preview', index)"
          >
            미리보기
          </UiButton>
          <UiButton
            v-if="canCreate"
            size="sm"
            class="flex-1"
            :aria-label="`${prefix(index)}새 페이지로 만들기`"
            @click="emit('create', index)"
          >
            새 페이지로 만들기
          </UiButton>
        </div>
      </template>
      <p v-if="item.error" class="text-red600-error" role="alert">{{ item.error }}</p>
    </li>
  </ul>
</template>
