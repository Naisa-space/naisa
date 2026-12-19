<script setup lang="ts">
import { UiTextField } from '@naisa/ui'
import { computed, useId } from 'vue'

import type { PartnerOption } from '@/entities/partner'
import { formatWon, vehicleSizeLabels } from '@/entities/quote-offer'

import { kstToday, type OfferErrors, type OfferForm, offerTotal } from '../model/offerForm'
import CostLines from './CostLines.vue'

/** 견적 입력. 총액은 입력에서 바로 계산해 보여 주고 서버가 다시 확인한다. */
defineProps<{ errors: OfferErrors; serviceOptions: PartnerOption[]; requestedServices: string[]; moveDate: string }>()
const form = defineModel<OfferForm>({ required: true })
const total = computed(() => offerTotal(form.value))
const vehicleId = useId()
</script>

<template>
  <div class="grid gap-4">
    <section class="card-white-base grid gap-6 p-5" aria-labelledby="offer-cost-title">
      <h2 id="offer-cost-title" class="text-black-h3">비용</h2>
      <UiTextField v-model="form.base" label="기본 비용 (원)" inputmode="numeric" placeholder="예: 1,000,000" :error="errors.base" />
      <CostLines v-model="form.details" title="상세 항목" hint="포장 자재처럼 기본 비용과 따로 받는 비용이에요. 총액에 들어가요." error-prefix="details" :errors="errors" />
      <CostLines v-model="form.fixedExtras" title="확정 추가 비용" hint="사다리차처럼 반드시 받는 추가 비용이에요. 총액에 들어가요." error-prefix="fixedExtras" :errors="errors" />
      <CostLines v-model="form.conditionalExtras" title="조건부 추가 비용" hint="조건이 생길 때만 받는 비용이에요. 총액에는 들어가지 않고 요청자에게 따로 보여요." error-prefix="conditionalExtras" :errors="errors" conditional />
    </section>

    <section class="card-white-base p-5" aria-labelledby="offer-transport-title">
      <h2 id="offer-transport-title" class="text-black-h3">차량과 작업 인원</h2>
      <div class="mt-4 grid gap-4 sm:grid-cols-3">
        <div class="flex flex-col gap-1">
          <label :for="vehicleId" class="text-gray700-label">차량 규모</label>
          <select :id="vehicleId" v-model="form.vehicleSize" class="input-white-base" :aria-invalid="!!errors.vehicleSize" :aria-describedby="errors.vehicleSize ? `${vehicleId}-message` : undefined">
            <option value="" disabled>골라 주세요</option>
            <option v-for="(label, code) in vehicleSizeLabels" :key="code" :value="code">{{ label }}</option>
          </select>
          <p v-if="errors.vehicleSize" :id="`${vehicleId}-message`" class="text-xs text-red600-error">{{ errors.vehicleSize }}</p>
        </div>
        <UiTextField v-model="form.vehicleCount" label="차량 수 (대)" inputmode="numeric" :error="errors.vehicleCount" />
        <UiTextField v-model="form.crewCount" label="작업 인원 (명)" inputmode="numeric" :error="errors.crewCount" />
      </div>
    </section>

    <section class="card-white-base p-5" aria-labelledby="offer-services-title">
      <h2 id="offer-services-title" class="text-black-h3">포함 서비스</h2>
      <p class="mt-1 text-gray500-small">확정 총액에 포함된 서비스만 골라 주세요.</p>
      <div class="mt-3 flex flex-wrap gap-x-5 gap-y-2" role="group" aria-labelledby="offer-services-title">
        <label v-for="option in serviceOptions" :key="option.code" class="flex items-center gap-2 text-gray700-psm">
          <input v-model="form.includedServices" type="checkbox" :value="option.code" />
          {{ option.label }}<span v-if="requestedServices.includes(option.code)" class="text-evergreen">(요청함)</span>
        </label>
      </div>
    </section>

    <section class="card-white-base p-5" aria-labelledby="offer-validity-title">
      <h2 id="offer-validity-title" class="text-black-h3">견적 유효기간</h2>
      <UiTextField v-model="form.validUntilDate" class="mt-4 sm:max-w-60" label="유효 종료일" type="date" :min="kstToday()" :max="moveDate" hint="고른 날 밤 12시 직전까지 유효해요. 이사일까지 고를 수 있어요." :error="errors.validUntilDate" />
    </section>

    <section class="card-white-base flex flex-wrap items-center justify-between gap-2 p-5" aria-label="확정 총액">
      <div>
        <span class="text-black-h3">확정 총액</span>
        <p class="text-gray500-small">기본 비용 + 상세 항목 + 확정 추가 비용</p>
      </div>
      <strong class="text-black-h2 text-evergreen" data-testid="offer-total" aria-live="polite">{{ formatWon(total) }}</strong>
    </section>
  </div>
</template>
