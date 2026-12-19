<script setup lang="ts">
import { UiTextField } from '@naisa/ui'
import { computed } from 'vue'

import { formatWon } from '@/entities/quote-offer'

import { type OfferErrors, type OfferForm, offerTotal } from '../model/offerForm'

/** 견적 입력. 총액은 입력에서 바로 계산해 보여 주고 서버가 다시 확인한다. */
defineProps<{ errors: OfferErrors }>()
const form = defineModel<OfferForm>({ required: true })
const total = computed(() => offerTotal(form.value))
</script>

<template>
  <div class="grid gap-4">
    <section class="card-white-base p-5" aria-labelledby="offer-cost-title">
      <h2 id="offer-cost-title" class="text-black-h3">비용</h2>
      <UiTextField v-model="form.base" class="mt-4" label="기본 비용 (원)" inputmode="numeric" placeholder="예: 1,000,000" :error="errors.base" />
    </section>
    <section class="card-white-base flex flex-wrap items-center justify-between gap-2 p-5" aria-label="확정 총액">
      <span class="text-black-h3">확정 총액</span>
      <strong class="text-black-h2 text-evergreen" data-testid="offer-total" aria-live="polite">{{ formatWon(total) }}</strong>
    </section>
  </div>
</template>
