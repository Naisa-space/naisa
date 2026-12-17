<script setup lang="ts">
import { ArrowLeft, Save } from '@lucide/vue'
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { formatDateTime } from '@/entities/partner'
import {
  fetchQuoteRequest,
  quoteErrorMessage,
  type QuoteRequest,
  saveQuoteDraft,
} from '@/entities/quote-request'
import {
  AddressStep,
  AttachmentsStep,
  ConditionStep,
  draftInputOf,
  isQuoteStep,
  QUOTE_STEPS,
  type QuoteForm,
  quoteFormOf,
  type QuoteStep,
  QuoteStepper,
  ReviewStep,
  ScheduleStep,
  ServicesStep,
} from '@/features/edit-quote-request'
import { PublishQuoteButton } from '@/features/publish-quote-request'

/**
 * 단계별 견적 요청 작성. 단계를 옮길 때와 `임시 저장`을 누를 때 서버에 저장하고, 단계는 주소에 둔다.
 * 새로고침·다른 기기에서도 서버의 작성 중 요청으로 이어서 쓴다. 게시·종료된 요청은 상세로 보낸다.
 */
const props = defineProps<{ id: string; requestId: string }>()
const route = useRoute()
const router = useRouter()
const projectId = computed(() => Number(props.id))
const request = ref<QuoteRequest | null>(null)
const form = ref<QuoteForm | null>(null)
const loadError = ref(false)
const saving = ref(false)
const saveError = ref('')

const step = computed<QuoteStep>(() => (isQuoteStep(route.query.step) ? route.query.step : 'address'))
const stepIndex = computed(() => QUOTE_STEPS.findIndex((item) => item.key === step.value))

async function load(): Promise<void> {
  loadError.value = false
  try {
    const loaded = await fetchQuoteRequest(projectId.value, Number(props.requestId))
    if (loaded.status !== 'DRAFT') {
      await router.replace(`/work-spaces/${props.id}/quotes/${loaded.id}`)
      return
    }
    request.value = loaded
    form.value = quoteFormOf(loaded)
  } catch {
    loadError.value = true
  }
}
watch(() => props.requestId, load, { immediate: true })

/** 지금 화면 값을 저장한다. 실패하면 입력값은 그대로 두고 알린다. */
async function save(): Promise<boolean> {
  if (!form.value || saving.value) return false
  saving.value = true
  saveError.value = ''
  try {
    request.value = await saveQuoteDraft(projectId.value, Number(props.requestId), draftInputOf(form.value))
    return true
  } catch (error) {
    saveError.value = quoteErrorMessage(error)
    return false
  } finally {
    saving.value = false
  }
}

async function go(next: QuoteStep): Promise<void> {
  if (next === step.value) return
  if (await save()) await router.replace({ query: { ...route.query, step: next } })
}

</script>

<template>
  <section aria-labelledby="quote-edit-title">
    <RouterLink :to="`/work-spaces/${id}/quotes`" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 이사 견적
    </RouterLink>
    <header class="mt-4 flex flex-wrap items-end justify-between gap-3">
      <div>
        <h1 id="quote-edit-title" class="text-black-h1">견적 요청 작성</h1>
        <p v-if="request" class="mt-1 text-gray500-small" aria-live="polite">
          {{ saving ? '저장 중…' : `마지막 저장 ${formatDateTime(request.updatedAt)}` }}
        </p>
      </div>
      <UiButton v-if="form" variant="outline" :loading="saving" loading-text="저장 중…" @click="save">
        <Save class="size-4" aria-hidden="true" /> 임시 저장
      </UiButton>
    </header>

    <UiAlert v-if="loadError" variant="danger" class="mt-6">
      견적 요청을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!form" class="mt-6 h-80" />
    <template v-else>
      <QuoteStepper class="mt-6" :current="step" @go="go" />
      <UiAlert v-if="saveError" variant="danger" class="mt-4">{{ saveError }}</UiAlert>
      <div class="card-white-base mt-4 p-6">
        <AddressStep v-if="step === 'address'" v-model="form" />
        <ScheduleStep v-else-if="step === 'schedule'" v-model="form" />
        <ConditionStep v-else-if="step === 'condition'" v-model="form" />
        <ServicesStep v-else-if="step === 'services'" v-model="form" />
        <AttachmentsStep
          v-else-if="step === 'attachments'"
          v-model="form"
          :project-id="projectId"
          :request-id="Number(requestId)"
          :save="save"
        />
        <ReviewStep v-else-if="request" :request="request" />
      </div>
      <div class="mt-4 flex justify-between gap-2">
        <UiButton variant="ghost" :disabled="stepIndex === 0 || saving" @click="go(QUOTE_STEPS[stepIndex - 1]!.key)">이전</UiButton>
        <UiButton v-if="stepIndex < QUOTE_STEPS.length - 1" :loading="saving" loading-text="저장 중…" @click="go(QUOTE_STEPS[stepIndex + 1]!.key)">
          저장하고 다음
        </UiButton>
        <PublishQuoteButton
          v-else-if="request"
          :project-id="projectId"
          :request="request"
          @published="(published) => router.push(`/work-spaces/${id}/quotes/${published.id}`)"
        />
      </div>
    </template>
  </section>
</template>
