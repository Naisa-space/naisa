<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import { formatDateTime, usePartnerProfileStore } from '@/entities/partner'
import { fetchPartnerRequest, formatRemaining, offerErrorMessage, type PartnerRequestDetail } from '@/entities/quote-offer'
import { emptyOfferForm, type OfferErrors, OfferForm } from '@/features/edit-quote-offer'
import { PartnerRequestSummaryCard } from '@/widgets/partner-request-summary'

/** 견적 작성. 모집 중이고 아직 견적을 내지 않은 요청에서만 입력할 수 있다. */
const props = defineProps<{ requestId: string }>()
const store = usePartnerProfileStore()
const request = ref<PartnerRequestDetail | null>(null)
const form = ref(emptyOfferForm())
const errors = ref<OfferErrors>({})
const error = ref('')
let generation = 0

async function load(): Promise<void> {
  const current = ++generation
  error.value = ''
  try {
    const loaded = await fetchPartnerRequest(Number(props.requestId))
    if (current === generation) request.value = loaded
  } catch (cause) {
    if (current === generation) error.value = offerErrorMessage(cause)
  }
}
watch(() => props.requestId, () => {
  request.value = null
  form.value = emptyOfferForm()
  errors.value = {}
  void load()
}, { immediate: true })

const blocked = computed(() => {
  if (!request.value) return ''
  if (request.value.myOffer) return '이미 견적을 낸 요청이에요. 낸 견적은 견적 관리에서 확인할 수 있어요.'
  return request.value.status === 'OPEN' ? '' : '모집이 끝나 견적을 낼 수 없어요.'
})
</script>

<template>
  <section aria-labelledby="offer-edit-title">
    <RouterLink :to="`/partner/console/requests/${requestId}`" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 견적 요청 #{{ requestId }}
    </RouterLink>
    <h1 id="offer-edit-title" class="mt-4 text-black-h1">견적 작성</h1>
    <UiAlert v-if="error" variant="danger" class="mt-6">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!request" class="mt-6 h-96" />
    <template v-else>
      <p class="mt-2 text-gray700-sub">모집 마감 {{ formatDateTime(request.closesAt) }} {{ formatRemaining(request.closesAt) }}</p>
      <details class="card-white-base mt-4 p-5">
        <summary class="cursor-pointer text-black-h4">이사 조건 다시 보기</summary>
        <PartnerRequestSummaryCard class="mt-4" :request="request" :options="store.options" />
      </details>
      <UiAlert v-if="blocked" variant="warning" class="mt-4">{{ blocked }}</UiAlert>
      <form v-else class="mt-4" novalidate @submit.prevent>
        <OfferForm
          v-model="form"
          :errors="errors"
          :service-options="store.options?.serviceOptions ?? []"
          :requested-services="request.services.serviceOptions"
          :move-date="request.schedule.moveDate"
        />
      </form>
    </template>
  </section>
</template>
