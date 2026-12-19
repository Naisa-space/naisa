<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { formatVolume } from '@/entities/moving-inventory'
import { CurrentMatchNotice, fetchCurrentMatch, type MatchSummary } from '@/entities/moving-match'
import { formatDateTime } from '@/entities/partner'
import {
  fetchQuoteInventory,
  fetchQuoteLayout,
  fetchQuoteRequest,
  fetchQuoteTargets,
  type QuoteInventory,
  type QuoteLayout,
  type QuoteRequest,
  type QuoteTargets,
  quoteStatusLabels,
} from '@/entities/quote-request'
import { ReviewStep } from '@/features/edit-quote-request'
import { QuoteRequestActions } from '@/features/manage-quote-request'

/** 견적 요청 상세. 게시 뒤에는 고정한 이삿짐·배치도를 보여 주고 진행 상태와 마감을 알린다. */
const props = defineProps<{ id: string; requestId: string }>()
const projectId = computed(() => Number(props.id))
const request = ref<QuoteRequest | null>(null)
const inventory = ref<QuoteInventory | null>(null)
const layout = ref<QuoteLayout | null>(null)
const targets = ref<QuoteTargets | null>(null)
const match = ref<MatchSummary | null>(null)
const failed = ref(false)
const notice = ref('')
const router = useRouter()

function cancelled(): void {
  notice.value = '견적 요청을 취소했어요. 필요하면 같은 조건으로 다시 요청할 수 있어요.'
  void load()
}
const reRequested = (next: QuoteRequest) => router.push(`/work-spaces/${props.id}/quotes/${next.id}/edit`)

async function load(): Promise<void> {
  failed.value = false
  // 안내용이라 실패해도 요청 상세는 그대로 보여 준다.
  const current = props.requestId
  fetchCurrentMatch(projectId.value).then((found) => {
    if (current === props.requestId) match.value = String(found?.requestId) === current ? found : null
  }, () => undefined)
  try {
    const requestId = Number(props.requestId)
    ;[request.value, inventory.value, layout.value, targets.value] = await Promise.all([
      fetchQuoteRequest(projectId.value, requestId),
      fetchQuoteInventory(projectId.value, requestId),
      fetchQuoteLayout(projectId.value, requestId),
      fetchQuoteTargets(projectId.value, requestId),
    ])
  } catch {
    failed.value = true
  }
}
watch(() => props.requestId, load, { immediate: true })

const remaining = computed(() => {
  if (!request.value?.closesAt || request.value.status !== 'OPEN') return ''
  const ms = new Date(`${request.value.closesAt}Z`).getTime() - Date.now()
  if (ms <= 0) return '곧 마감돼요'
  const hours = Math.floor(ms / 3600_000)
  return hours >= 24 ? `${Math.floor(hours / 24)}일 ${hours % 24}시간 남음` : `${hours}시간 ${Math.floor((ms % 3600_000) / 60_000)}분 남음`
})
const badge = (status: QuoteRequest['status']) =>
  status === 'OPEN' || status === 'MATCHED' ? 'confirmed' : status === 'DRAFT' ? 'planned' : status === 'CANCELLED' ? 'danger' : 'neutral'
</script>

<template>
  <section aria-labelledby="quote-detail-title">
    <RouterLink :to="`/work-spaces/${id}/quotes`" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 이사 견적
    </RouterLink>
    <UiAlert v-if="failed" variant="danger" class="mt-6">
      견적 요청을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!request" class="mt-6 h-80" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="quote-detail-title" class="text-black-h1">견적 요청 #{{ request.id }}</h1>
        <UiBadge :variant="badge(request.status)" data-testid="quote-status">{{ quoteStatusLabels[request.status] }}</UiBadge>
        <RouterLink v-if="request.status === 'DRAFT'" :to="`/work-spaces/${id}/quotes/${request.id}/edit`" class="btn btn-sm btn-evergreen-primary">이어서 작성</RouterLink>
        <RouterLink v-else :to="`/work-spaces/${id}/quotes/${request.id}/offers`" class="btn btn-sm btn-evergreen-primary">받은 견적 보기</RouterLink>
      </header>

      <UiAlert v-if="notice" variant="success" class="mt-4">{{ notice }}</UiAlert>
      <CurrentMatchNotice v-if="match" class="mt-4" :match="match" :to="`/work-spaces/${id}/matches/${match.id}`" />
      <QuoteRequestActions :project-id="projectId" :request="request" @cancelled="cancelled" @re-requested="reRequested" />

      <section class="card-white-base mt-4 grid gap-1 p-5 text-gray700-psm" aria-label="진행 상태">
        <p v-if="request.publishedAt">게시 {{ formatDateTime(request.publishedAt) }}</p>
        <p v-if="request.closesAt">마감 {{ formatDateTime(request.closesAt) }} <strong v-if="remaining" class="text-evergreen">{{ remaining }}</strong></p>
        <p v-if="request.status === 'CANCELLED'">취소 {{ formatDateTime(request.cancelledAt) }}<template v-if="request.cancelReason"> · {{ request.cancelReason }}</template></p>
        <p v-if="request.previousRequestId">
          <RouterLink :to="`/work-spaces/${id}/quotes/${request.previousRequestId}`" class="text-evergreen-a">이전 요청 #{{ request.previousRequestId }}</RouterLink>을 바탕으로 다시 요청했어요.
        </p>
        <p v-if="targets?.regionCode">출발지 지역 기준 견적 가능 업체 {{ targets.count }}곳</p>
      </section>

      <ReviewStep class="mt-4" :request="request" />

      <section v-if="inventory" class="card-white-base mt-4 p-5" aria-labelledby="detail-inventory-title">
        <h2 id="detail-inventory-title" class="text-black-h3">
          이삿짐 <UiBadge :variant="inventory.live ? 'planned' : 'confirmed'">{{ inventory.live ? '현재 목록' : `${formatDateTime(inventory.capturedAt)} 고정` }}</UiBadge>
        </h2>
        <p class="mt-2 text-gray700-psm" data-testid="detail-inventory-summary">
          이사 대상 {{ inventory.items.length }}개 · 예상 {{ formatVolume(inventory.summary.totalVolumeM3) }}
        </p>
        <ul class="mt-2 grid gap-1 text-gray700-psm">
          <li v-for="item in inventory.items" :key="item.id">{{ item.name }} ×{{ item.quantity }}</li>
        </ul>
      </section>
      <section v-if="layout" class="card-white-base mt-4 p-5" aria-labelledby="detail-layout-title">
        <h2 id="detail-layout-title" class="text-black-h3">배치도</h2>
        <p class="mt-2 text-gray700-psm">
          <template v-if="layout.pinned">저장 버전 {{ layout.versionNo }}번 ‘{{ layout.versionName }}’ ({{ formatDateTime(layout.pinnedAt) }} 고정)</template>
          <template v-else>게시할 때 지금 배치가 저장 버전으로 고정돼요.</template>
          · 페이지 {{ layout.pageCount }}개
        </p>
      </section>
    </template>
  </section>
</template>
