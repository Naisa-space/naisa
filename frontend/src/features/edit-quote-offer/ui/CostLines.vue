<script setup lang="ts">
import { Plus, X } from '@lucide/vue'
import { UiButton, UiTextField } from '@naisa/ui'

import { type CostLineForm, emptyLine, type OfferErrors, offerLimits } from '../model/offerForm'

/** 이름·금액 줄 목록. conditional이면 발생 조건도 받는다. */
defineProps<{ title: string; hint: string; errorPrefix: string; errors: OfferErrors; conditional?: boolean }>()
const lines = defineModel<CostLineForm[]>({ required: true })
const remove = (id: number) => { lines.value = lines.value.filter((line) => line.id !== id) }
</script>

<template>
  <fieldset class="min-w-0">
    <legend class="text-black-h4">{{ title }}</legend>
    <p class="mt-1 text-gray500-small">{{ hint }}</p>
    <ul v-if="lines.length" class="mt-3 grid gap-3">
      <li v-for="(line, index) in lines" :key="line.id" class="flex items-start gap-2">
        <div class="grid min-w-0 flex-1 gap-2 sm:grid-cols-2">
          <UiTextField v-model="line.name" :label="`${title} ${index + 1} 이름`" :maxlength="offerLimits.name" :error="errors[`${errorPrefix}.${index}.name`]" />
          <UiTextField v-model="line.amount" :label="`${title} ${index + 1} 금액 (원)`" inputmode="numeric" :error="errors[`${errorPrefix}.${index}.amount`]" />
          <UiTextField
            v-if="conditional"
            v-model="line.condition"
            class="sm:col-span-2"
            :label="`${title} ${index + 1} 발생 조건`"
            :maxlength="offerLimits.condition"
            placeholder="예: 작업 시작이 1시간 이상 늦어질 때"
            :error="errors[`${errorPrefix}.${index}.condition`]"
          />
        </div>
        <button type="button" class="mt-6 flex size-9 items-center justify-center rounded-button text-gray700 hover:bg-gray100" :aria-label="`${title} ${index + 1} 삭제`" @click="remove(line.id)">
          <X class="size-4" aria-hidden="true" />
        </button>
      </li>
    </ul>
    <UiButton class="mt-3" size="sm" variant="outline" :disabled="lines.length >= offerLimits.lines" @click="lines.push(emptyLine())">
      <Plus class="size-4" aria-hidden="true" /> {{ title }} 추가
    </UiButton>
  </fieldset>
</template>
