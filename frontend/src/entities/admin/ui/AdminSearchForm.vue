<script setup lang="ts">
import { UiButton } from '@naisa/ui'
import { ref, useId, watch } from 'vue'

import { periodError } from '../lib/listQuery'

/** 기간(한국 날짜, 양 끝 포함)과 검색어. 확인한 조건만 내보낸다. placeholder가 없으면 검색어를 받지 않는다. */
const props = defineProps<{
  from?: string
  to?: string
  q?: string
  periodLabel: string
  placeholder?: string
  maxDays?: number
}>()
const emit = defineEmits<{ search: [query: { from?: string; to?: string; q?: string }] }>()
const start = ref('')
const end = ref('')
const keyword = ref('')
const error = ref('')
const errorId = useId()
watch(() => [props.from, props.to, props.q], () => {
  start.value = props.from ?? ''
  end.value = props.to ?? ''
  keyword.value = props.q ?? ''
  error.value = ''
}, { immediate: true })

function submit(): void {
  error.value = periodError(start.value, end.value, props.maxDays)
  if (error.value) return
  const period = { from: start.value || undefined, to: end.value || undefined }
  emit('search', props.placeholder ? { ...period, q: keyword.value.trim() || undefined } : period)
}
</script>

<template>
  <form class="flex flex-wrap items-end gap-2" role="search" @submit.prevent="submit">
    <fieldset class="flex flex-wrap items-center gap-2" :aria-describedby="error ? errorId : undefined">
      <legend class="mb-1 text-gray700-label">{{ periodLabel }}</legend>
      <input v-model="start" class="input-white-base w-40" type="date" aria-label="시작일" max="9999-12-31" />
      <span aria-hidden="true">~</span>
      <input v-model="end" class="input-white-base w-40" type="date" aria-label="종료일" max="9999-12-31" />
    </fieldset>
    <input
      v-if="placeholder" v-model="keyword" class="input-white-base w-60" type="search"
      :placeholder="placeholder" :aria-label="placeholder" maxlength="100"
    />
    <UiButton type="submit" variant="outline">조회</UiButton>
    <p v-if="error" :id="errorId" class="w-full text-xs text-red600-error" role="alert">{{ error }}</p>
  </form>
</template>
