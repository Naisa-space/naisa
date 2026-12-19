<script setup lang="ts">
import { UiButton, UiTextField } from '@naisa/ui'
import { computed, ref, useId, watch } from 'vue'

import type { PartnerOptions } from '@/entities/partner'

import { filterError, filterFromQuery, isFiltered, type RequestFilter } from '../model/filter'

/** 지역·이사일·이사 유형 검색. 조건은 검색을 눌러야 적용한다. 선택지는 서버 목록을 쓴다. */
const props = defineProps<{ applied: RequestFilter; options: PartnerOptions | null }>()
const emit = defineEmits<{ search: [filter: RequestFilter] }>()
const form = ref<RequestFilter>({ ...props.applied })
watch(() => props.applied, (applied) => (form.value = { ...applied }))
const error = computed(() => filterError(form.value))
const id = useId()
const selects = computed(() => [
  { key: 'fromRegion' as const, label: '출발지', options: props.options?.regions ?? [] },
  { key: 'toRegion' as const, label: '도착지', options: props.options?.regions ?? [] },
  { key: 'moveType' as const, label: '이사 유형', options: props.options?.moveTypes ?? [] },
])

function search(): void {
  if (!error.value) emit('search', form.value)
}
</script>

<template>
  <form class="card-white-base grid gap-3 p-4 sm:grid-cols-3" role="search" aria-label="견적 요청 검색" @submit.prevent="search">
    <div v-for="select in selects" :key="select.key" class="flex min-w-0 flex-col gap-1">
      <label :for="`${id}-${select.key}`" class="text-gray700-label">{{ select.label }}</label>
      <select :id="`${id}-${select.key}`" v-model="form[select.key]" class="input-white-base">
        <option value="">전체</option>
        <option v-for="option in select.options" :key="option.code" :value="option.code">{{ option.label }}</option>
      </select>
    </div>
    <UiTextField v-model="form.moveDateFrom" type="date" label="이사일 시작" />
    <UiTextField v-model="form.moveDateTo" type="date" label="이사일 끝" :error="error" />
    <div class="flex items-end gap-2">
      <UiButton type="submit" :disabled="!!error">검색</UiButton>
      <UiButton v-if="isFiltered(applied)" type="button" variant="ghost" @click="emit('search', filterFromQuery({}))">초기화</UiButton>
    </div>
  </form>
</template>
