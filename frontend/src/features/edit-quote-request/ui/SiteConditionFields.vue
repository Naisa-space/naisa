<script setup lang="ts">
import { computed, useId } from 'vue'

import { type ParkingCondition, parkingLabels } from '@/entities/quote-request'

import type { QuoteForm } from '../model/quoteForm'

type Condition = QuoteForm['originCondition']

/** 한 곳의 작업 환경: 층수(지하는 음수), 엘리베이터, 주차 */
const props = defineProps<{ legend: string }>()
const condition = defineModel<Condition>({ required: true })
const floorId = useId()
const name = useId()
const parkings = Object.entries(parkingLabels) as [ParkingCondition, string][]
const floorError = computed(() => {
  const value = condition.value.floor.trim()
  if (!value) return ''
  const floor = Number(value)
  return !Number.isInteger(floor) || floor === 0 || floor < -5 || floor > 99
    ? '층수는 지하 5층(-5)부터 99층까지, 0을 뺀 정수예요.' : ''
})
const update = (patch: Partial<Condition>) => (condition.value = { ...condition.value, ...patch })
</script>

<template>
  <fieldset class="grid gap-4">
    <legend class="text-black-h4">{{ props.legend }}</legend>
    <div class="flex max-w-40 flex-col gap-1">
      <label :for="floorId" class="text-gray700-label">{{ legend }} 층수</label>
      <input
        :id="floorId"
        class="input-white-base"
        type="number"
        inputmode="numeric"
        min="-5"
        max="99"
        :value="condition.floor"
        :aria-invalid="!!floorError"
        @input="update({ floor: ($event.target as HTMLInputElement).value })"
      />
      <p v-if="floorError" class="text-xs text-red600-error">{{ floorError }}</p>
      <p v-else class="text-gray500-small">지하는 -1처럼 입력해요</p>
    </div>
    <fieldset>
      <legend class="text-gray700-label">{{ legend }} 엘리베이터</legend>
      <div class="mt-2 flex gap-2">
        <label v-for="[value, label] in [[true, '사용 가능'], [false, '없음·사용 불가']] as const" :key="label"
          class="flex cursor-pointer items-center gap-2 rounded-input border border-gray200 px-3 py-2 text-sm has-checked:border-evergreen has-checked:bg-green50">
          <input type="radio" :name="`${name}-elevator`" class="accent-evergreen" :checked="condition.elevator === value"
            @change="update({ elevator: value })" />
          {{ label }}
        </label>
      </div>
    </fieldset>
    <fieldset>
      <legend class="text-gray700-label">{{ legend }} 주차</legend>
      <div class="mt-2 flex flex-wrap gap-2">
        <label v-for="[value, label] in parkings" :key="value"
          class="flex cursor-pointer items-center gap-2 rounded-input border border-gray200 px-3 py-2 text-sm has-checked:border-evergreen has-checked:bg-green50">
          <input type="radio" :name="`${name}-parking`" class="accent-evergreen" :checked="condition.parking === value"
            @change="update({ parking: value })" />
          {{ label }}
        </label>
      </div>
    </fieldset>
  </fieldset>
</template>
