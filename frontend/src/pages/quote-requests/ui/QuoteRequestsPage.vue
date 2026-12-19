<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { formatDateTime } from '@/entities/partner'
import {
  fetchQuoteDraft,
  fetchQuoteRequests,
  type QuoteRequest,
  type QuoteRequestSummary,
  quoteStatusLabels,
} from '@/entities/quote-request'
import { StartQuoteButton } from '@/features/start-quote-request'

/** 프로젝트의 이사 견적 요청. 작성 중 요청이 있으면 이어서 쓰고, 없으면 새로 시작한다. */
const { id } = defineProps<{ id: string }>()
const router = useRouter()
const projectId = computed(() => Number(id))
const draft = ref<QuoteRequest | null>(null)
const requests = ref<QuoteRequestSummary[]>([])
const status = ref<'loading' | 'ready' | 'error'>('loading')

async function load(): Promise<void> {
  status.value = 'loading'
  try {
    ;[draft.value, requests.value] = await Promise.all([
      fetchQuoteDraft(projectId.value),
      fetchQuoteRequests(projectId.value),
    ])
    status.value = 'ready'
  } catch {
    status.value = 'error'
  }
}
watch(projectId, load, { immediate: true })

const linkOf = (request: QuoteRequestSummary) =>
  request.status === 'DRAFT' ? `/work-spaces/${id}/quotes/${request.id}/edit` : `/work-spaces/${id}/quotes/${request.id}`
const edit = (request: QuoteRequest) => router.push(`/work-spaces/${id}/quotes/${request.id}/edit`)
</script>

<template>
  <section aria-labelledby="quotes-title">
    <RouterLink :to="{ name: 'workspace', params: { id } }" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 워크스페이스로 돌아가기
    </RouterLink>
    <div class="mt-4 flex items-center gap-2"><UiBadge variant="role">이사 견적</UiBadge></div>
    <h1 id="quotes-title" class="mt-3 text-black-h1">이사 견적 요청</h1>
    <p class="mt-2 text-gray700-sub">이사 조건과 이삿짐·배치도를 보내 여러 업체의 견적을 받아요.</p>
    <RouterLink :to="`/work-spaces/${id}/matches`" class="text-evergreen-a mt-2 inline-block">업체 매칭 이력</RouterLink>

    <UiSkeleton v-if="status === 'loading'" class="mt-6 h-32" />
    <UiAlert v-else-if="status === 'error'" variant="danger" class="mt-6">
      견적 요청을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <section v-else class="card-white-base mt-6 grid gap-3 p-6" aria-labelledby="quote-entry-title">
      <template v-if="draft">
        <h2 id="quote-entry-title" class="text-black-h3">작성 중인 견적 요청이 있어요</h2>
        <p class="text-gray700-psm">마지막 저장 {{ formatDateTime(draft.updatedAt) }} · 남은 항목 {{ draft.missing.length }}개</p>
        <UiButton class="justify-self-start" size="lg" @click="edit(draft)">이어서 작성하기</UiButton>
      </template>
      <template v-else>
        <h2 id="quote-entry-title" class="text-black-h3">새 견적 요청</h2>
        <p class="text-gray700-psm">주소·일정·작업 환경을 입력하고 이삿짐과 배치도를 첨부해요. 작성 중에는 언제든 저장해 두고 이어서 쓸 수 있어요.</p>
        <StartQuoteButton class="justify-self-start" :project-id="projectId" @started="edit" />
      </template>
    </section>

    <section v-if="requests.length > 0" class="card-white-base mt-4 p-6" aria-labelledby="quote-history-title">
      <h2 id="quote-history-title" class="text-black-h3">내 견적 요청</h2>
      <ul class="mt-3 divide-y divide-gray200">
        <li v-for="item in requests" :key="item.id" class="flex flex-wrap items-center gap-3 py-3">
          <RouterLink :to="linkOf(item)" class="text-evergreen-a font-medium">요청 #{{ item.id }}</RouterLink>
          <UiBadge :variant="item.status === 'OPEN' || item.status === 'MATCHED' ? 'confirmed' : item.status === 'CANCELLED' ? 'danger' : 'neutral'">
            {{ quoteStatusLabels[item.status] }}
          </UiBadge>
          <span class="text-gray700-psm">{{ item.moveDate ?? '날짜 미정' }} · {{ item.fromRegion ?? '-' }} → {{ item.toRegion ?? '-' }}</span>
          <span v-if="item.closesAt" class="text-gray500-small">마감 {{ formatDateTime(item.closesAt) }}</span>
          <span v-if="item.previousRequestId" class="text-gray500-small">#{{ item.previousRequestId }} 재요청</span>
        </li>
      </ul>
    </section>
  </section>
</template>
