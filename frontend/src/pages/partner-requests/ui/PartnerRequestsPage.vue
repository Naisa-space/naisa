<script setup lang="ts">
import { UiAlert, UiButton, UiEmptyState, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { formatDateTime, usePartnerProfileStore } from '@/entities/partner'
import { codeLabel, fetchPartnerRequests, formatRemaining, type Page, type PartnerRequestSummary } from '@/entities/quote-offer'
import { preferredTimeLabels } from '@/entities/quote-request'
import { filterFromQuery, filterToQuery, isFiltered, type RequestFilter, RequestFilterForm } from '@/features/filter-partner-requests'

/** 지금 견적을 낼 수 있는 신규 요청. 검색 조건과 페이지는 주소에 두어 상세에서 돌아와도 유지한다. */
const route = useRoute()
const router = useRouter()
const store = usePartnerProfileStore()
const result = ref<Page<PartnerRequestSummary> | null>(null)
const status = ref<'loading' | 'ready' | 'error'>('loading')
const page = computed(() => Math.max(0, Number(route.query.page) || 0))
const filter = computed(() => filterFromQuery(route.query))
let generation = 0

const navigate = (query: Record<string, string | undefined>) => router.replace({ query: { ...route.query, ...query } })

const search = (next: RequestFilter) => navigate({ ...filterToQuery(next), page: undefined })

async function load(): Promise<void> {
  const current = ++generation
  status.value = 'loading'
  try {
    const loaded = await fetchPartnerRequests({ ...filterToQuery(filter.value), page: page.value, size: 20 })
    if (current !== generation) return
    result.value = loaded
    status.value = 'ready'
  } catch {
    if (current === generation) status.value = 'error'
  }
}
watch(() => route.query, load, { immediate: true })

const region = (code: string) => codeLabel(store.options?.regions, code)
</script>

<template>
  <section aria-labelledby="partner-requests-title">
    <h1 id="partner-requests-title" class="text-black-h1">신규 견적 요청</h1>
    <p class="mt-2 text-gray700-sub">서비스 지역과 이사 유형에 맞고 아직 견적을 내지 않은 요청이에요.</p>
    <RequestFilterForm class="mt-6" :applied="filter" :options="store.options" @search="search" />

    <UiAlert v-if="status === 'error'" variant="danger" class="mt-6">
      견적 요청을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!result" class="mt-6 h-64" />
    <template v-else>
      <p class="mt-6 text-gray500-small" aria-live="polite">총 {{ result.totalElements }}건</p>
      <UiEmptyState
        v-if="result.content.length === 0"
        class="card-white-base mt-2 p-10"
        :image="characterClipboard"
        :title="isFiltered(filter) ? '조건에 맞는 요청이 없어요' : '견적을 낼 수 있는 요청이 없어요'"
        :description="isFiltered(filter) ? '검색 조건을 바꿔 보세요.' : '새 요청이 올라오면 여기에 보여요.'"
      />
      <ul v-else class="mt-2 grid gap-3" :aria-busy="status === 'loading'">
        <li v-for="item in result.content" :key="item.id">
          <RouterLink :to="`/partner/console/requests/${item.id}`" class="card-white-base block p-5 hover:bg-gray100">
            <span class="flex flex-wrap items-baseline justify-between gap-2">
              <strong class="text-black-h4">{{ region(item.fromRegion) }} → {{ region(item.toRegion) }}</strong>
              <span class="text-sm font-medium text-evergreen">{{ formatRemaining(item.closesAt) || '마감됨' }}</span>
            </span>
            <span class="mt-1 block text-gray700-psm">
              이사일 {{ item.moveDate }} · {{ preferredTimeLabels[item.preferredTime] }} · {{ codeLabel(store.options?.moveTypes, item.moveType) }}
            </span>
            <span class="mt-1 block text-gray500-small">
              요청 #{{ item.id }} · 게시 {{ formatDateTime(item.publishedAt) }} ·
              이삿짐 {{ item.includeInventory ? '첨부' : '없음' }} · 배치도 {{ item.attachLayout ? '첨부' : '없음' }}
            </span>
          </RouterLink>
        </li>
      </ul>
      <nav v-if="result.totalPages > 1" class="mt-4 flex items-center justify-center gap-3" aria-label="요청 목록 페이지">
        <UiButton size="sm" variant="outline" :disabled="page === 0" @click="navigate({ page: String(page - 1) })">이전</UiButton>
        <span class="text-gray700-psm">{{ page + 1 }} / {{ result.totalPages }}</span>
        <UiButton size="sm" variant="outline" :disabled="page + 1 >= result.totalPages" @click="navigate({ page: String(page + 1) })">다음</UiButton>
      </nav>
    </template>
  </section>
</template>
