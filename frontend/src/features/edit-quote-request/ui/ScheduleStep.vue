<script setup lang="ts">
import { computed, useId } from 'vue'

import { type PreferredTime, preferredTimeLabels } from '@/entities/quote-request'

import type { QuoteForm } from '../model/quoteForm'

/** 2단계: 이사 예정일(한국 날짜)과 희망 시간대. 서버와 같이 오늘부터 1년 안만 고를 수 있다. */
const form = defineModel<QuoteForm>({ required: true })
const dateId = useId()
const kstToday = () => new Date(Date.now() + 9 * 3600_000).toISOString().slice(0, 10)
const min = computed(kstToday)
const max = computed(() => {
  const date = new Date(`${kstToday()}T00:00:00Z`)
  date.setUTCFullYear(date.getUTCFullYear() + 1)
  return date.toISOString().slice(0, 10)
})
const times = Object.entries(preferredTimeLabels) as [PreferredTime, string][]
</script>

<template>
  <div class="grid gap-6">
    <div class="flex max-w-xs flex-col gap-1">
      <label :for="dateId" class="text-gray700-label">이사 예정일</label>
      <input :id="dateId" v-model="form.moveDate" type="date" class="input-white-base" :min="min" :max="max" />
      <p class="text-gray500-small">견적 모집은 이사 전날 18시 전에 끝나요. 너무 가까운 날짜는 게시할 수 없어요.</p>
    </div>
    <fieldset>
      <legend class="text-gray700-label">희망 시간</legend>
      <div class="mt-2 flex flex-wrap gap-2">
        <label
          v-for="[value, label] in times"
          :key="value"
          class="flex cursor-pointer items-center gap-2 rounded-input border border-gray200 px-3 py-2 text-sm has-checked:border-evergreen has-checked:bg-green50"
        >
          <input v-model="form.preferredTime" type="radio" name="preferred-time" :value="value" class="accent-evergreen" />
          {{ label }}
        </label>
      </div>
    </fieldset>
  </div>
</template>
