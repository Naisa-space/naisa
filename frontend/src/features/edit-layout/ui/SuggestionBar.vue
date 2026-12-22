<script setup lang="ts">
import { UiAlert, UiButton } from '@naisa/ui'
import { computed } from 'vue'

export interface SuggestionReport {
  summary: string
  /** 추천에 반영한 MIBT 취향 이름 */
  mibt?: string
  /** 새로 놓는 가구 수 */
  added?: number
  /** 추천대로 옮긴 가구 수 */
  moved: number
  /** 추천에 있지만 지금 페이지에 없는 가구 수 */
  missing: number
  /** 간섭이 있는 가구 수 */
  issuesBefore: number
  issuesAfter: number
}

const {
  report,
  canApply = true,
  saveError,
} = defineProps<{
  report: SuggestionReport
  /** 보기 권한이거나 서버와 맞추는 중이면 적용할 수 없다. */
  canApply?: boolean
  /** 추천안으로 저장하지 못한 이유(페이지 한도 등) */
  saveError?: string
}>()
const emit = defineEmits<{ apply: []; save: []; cancel: [] }>()

/** 간섭이 늘면 주의를 준다. 줄거나 같으면 알리기만 한다. */
const variant = computed(() => (report.issuesAfter > report.issuesBefore ? 'warning' : 'info'))
const issues = computed(() => {
  const { issuesBefore: before, issuesAfter: after } = report
  if (!before && !after) return '겹치거나 문을 막는 가구가 없어요.'
  if (before === after) return `겹치거나 문을 막는 가구는 그대로 ${after}개예요.`
  return `겹치거나 문을 막는 가구가 ${before}개에서 ${after}개가 돼요.`
})
</script>

<template>
  <UiAlert :variant="variant" class="rounded-none" aria-label="AI 배치 추천 미리보기">
    <p class="font-semibold">AI 추천 배치를 미리 보고 있어요</p>
    <p v-if="report.summary">{{ report.summary }}</p>
    <p v-if="report.mibt">내 MIBT 취향({{ report.mibt }})을 반영했어요.</p>
    <p>
      <template v-if="report.moved">가구 {{ report.moved }}개를 옮겨요.</template>
      <template v-if="report.added">새 가구 {{ report.added }}개를 구매 예정으로 놓아요.</template> {{ issues }}
      <template v-if="report.missing">
        지금 없는 가구 {{ report.missing }}개는 빼고 보여 줘요.
      </template>
    </p>
    <p v-if="!canApply">지금은 적용할 수 없어요. 미리보기만 할 수 있어요.</p>
    <p v-if="saveError" role="alert">{{ saveError }}</p>
    <template #action>
      <div class="flex shrink-0 gap-2">
        <UiButton size="sm" variant="ghost" @click="emit('cancel')">닫기</UiButton>
        <UiButton v-if="canApply" size="sm" variant="outline" @click="emit('save')">
          새 추천안으로 저장
        </UiButton>
        <UiButton v-if="canApply" size="sm" @click="emit('apply')">이대로 적용</UiButton>
      </div>
    </template>
  </UiAlert>
</template>
