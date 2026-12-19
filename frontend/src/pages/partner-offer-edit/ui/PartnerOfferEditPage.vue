<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, nextTick, ref, useTemplateRef, watch } from 'vue'
import { useRouter } from 'vue-router'

import { formatDateTime, usePartnerProfileStore } from '@/entities/partner'
import {
  fetchPartnerOffer,
  fetchPartnerRequest,
  formatRemaining,
  offerErrorMessage,
  type OfferInput,
  type PartnerOffer,
  type PartnerRequestDetail,
} from '@/entities/quote-offer'
import {
  emptyOfferForm,
  kstToday,
  type OfferErrors,
  OfferForm,
  offerFormOf,
  offerInputOf,
  OfferReviewModal,
  validateOffer,
} from '@/features/edit-quote-offer'
import { PartnerRequestSummaryCard } from '@/widgets/partner-request-summary'

/** 견적 작성(requestId)과 수정(offerId). 작성은 아직 견적을 내지 않은 모집 중 요청, 수정은 editable 견적만 된다. */
const props = defineProps<{ requestId?: string; offerId?: string }>()
const store = usePartnerProfileStore()
const request = ref<PartnerRequestDetail | null>(null)
const offer = ref<PartnerOffer | null>(null)
const form = ref(emptyOfferForm())
const errors = ref<OfferErrors>({})
const error = ref('')
const notice = ref('')
const input = ref<OfferInput | null>(null)
const reviewing = ref(false)
const formElement = useTemplateRef<HTMLFormElement>('formElement')
const router = useRouter()
let generation = 0

async function load(): Promise<void> {
  const current = ++generation
  error.value = ''
  try {
    const editing = props.offerId ? await fetchPartnerOffer(Number(props.offerId)) : null
    const loaded = await fetchPartnerRequest(editing?.request.id ?? Number(props.requestId))
    if (current !== generation) return
    request.value = loaded
    offer.value = editing
    if (editing) form.value = offerFormOf(editing)
  } catch (cause) {
    if (current === generation) error.value = offerErrorMessage(cause)
  }
}
watch(() => [props.requestId, props.offerId], () => {
  request.value = null
  offer.value = null
  form.value = emptyOfferForm()
  errors.value = {}
  notice.value = ''
  void load()
}, { immediate: true })

const back = computed(() =>
  props.offerId
    ? { to: `/partner/console/offers/${props.offerId}`, label: '제출한 견적' }
    : { to: `/partner/console/requests/${props.requestId}`, label: `견적 요청 #${props.requestId}` })
const blocked = computed(() => {
  if (!request.value) return ''
  if (offer.value) return offer.value.editable ? '' : '모집이 끝났거나 철회한 견적이라 고칠 수 없어요.'
  if (request.value.myOffer) return '이미 견적을 낸 요청이에요. 낸 견적은 견적 관리에서 확인할 수 있어요.'
  return request.value.status === 'OPEN' ? '' : '모집이 끝나 견적을 낼 수 없어요.'
})

/** 검증을 통과하면 확인 창을 열고, 아니면 첫 번째 잘못된 입력으로 옮긴다. */
async function review(): Promise<void> {
  if (!request.value) return
  errors.value = validateOffer(form.value, kstToday(), request.value.schedule.moveDate)
  if (Object.keys(errors.value).length > 0) {
    await nextTick()
    formElement.value?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
    return
  }
  input.value = offerInputOf(form.value)
  reviewing.value = true
}

/** 다른 곳에서 먼저 바뀌었으면 최신 상태를 다시 읽는다. 수정 화면은 저장된 내용으로 다시 채운다. */
function onBlocked(message: string): void {
  notice.value = offer.value ? `${message} 저장된 최신 내용을 다시 불러왔어요.` : message
  void load()
}
</script>

<template>
  <section aria-labelledby="offer-edit-title">
    <RouterLink :to="back.to" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> {{ back.label }}
    </RouterLink>
    <h1 id="offer-edit-title" class="mt-4 text-black-h1">{{ offerId ? '견적 수정' : '견적 작성' }}</h1>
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
      <UiAlert v-if="blocked || notice" variant="warning" class="mt-4">{{ blocked || notice }}</UiAlert>
      <form v-if="!blocked" ref="formElement" class="mt-4" novalidate @submit.prevent="review">
        <OfferForm
          v-model="form"
          :errors="errors"
          :service-options="store.options?.serviceOptions ?? []"
          :requested-services="request.services.serviceOptions"
          :move-date="request.schedule.moveDate"
        />
        <UiAlert v-if="Object.keys(errors).length > 0" variant="danger" class="mt-4">입력하지 않았거나 잘못된 항목이 있어요. 표시된 곳을 확인해 주세요.</UiAlert>
        <div class="mt-4 flex justify-end"><UiButton type="submit" size="lg">견적 확인하기</UiButton></div>
      </form>
      <OfferReviewModal
        v-if="input"
        v-model:open="reviewing"
        :request-id="request.id"
        :input="input"
        :editing="offer ?? undefined"
        :service-options="store.options?.serviceOptions ?? []"
        @saved="(saved) => router.push(`/partner/console/offers/${saved.id}`)"
        @blocked="onBlocked"
      />
    </template>
  </section>
</template>
