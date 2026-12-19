<script setup lang="ts">
import { UiAlert, UiButton, UiEmptyState, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { MatchCard, matchErrorMessage, type MatchQuery, type MatchSummary } from '@/entities/moving-match'
import type { Page } from '@/entities/quote-offer'

import type { MatchFilter } from '../model/types'

/** 매칭 목록. 상태 묶음과 쪽 번호는 주소에 두어 상세에서 돌아와도 유지한다. 첫 filter가 기본이다. */
const props = defineProps<{
  fetcher: (query: MatchQuery) => Promise<Page<MatchSummary>>
  filters: [MatchFilter, ...MatchFilter[]]
  sort?: MatchQuery['sort']
  linkOf: (match: MatchSummary) => string
  regions?: { code: string; label: string }[]
  emptyTitle: string
  emptyDescription: string
}>()
/** 카드 아래에 놓을 동작(리뷰 쓰기 등) */
defineSlots<{ actions?(props: { match: MatchSummary }): unknown }>()
const route = useRoute()
const router = useRouter()
const result = ref<Page<MatchSummary> | null>(null)
const status = ref<'loading' | 'ready' | 'error'>('loading')
const error = ref('')
const page = computed(() => Math.max(0, Math.trunc(Number(route.query.page)) || 0))
const navigate = (query: Record<string, string | undefined>) => router.replace({ query: { ...route.query, ...query } })
const filter = computed({
  get: () => (props.filters.find((item) => item.value === route.query.state) ?? props.filters[0]).value,
  set: (value) => void navigate({ state: value === props.filters[0].value ? undefined : value, page: undefined }),
})
let generation = 0

async function load(): Promise<void> {
  const current = ++generation
  status.value = 'loading'
  try {
    const state = props.filters.find((item) => item.value === filter.value)?.states
    const loaded = await props.fetcher({ state, sort: props.sort, page: page.value, size: 20 })
    if (current !== generation) return
    result.value = loaded
    status.value = 'ready'
  } catch (cause) {
    if (current !== generation) return
    error.value = matchErrorMessage(cause)
    status.value = 'error'
  }
}
watch([() => props.fetcher, filter, page], load, { immediate: true })
</script>

<template>
  <div>
    <UiSegmentedControl v-if="filters.length > 1" v-model="filter" class="mb-4" label="매칭 상태" :options="filters" />
    <UiAlert v-if="status === 'error'" variant="danger">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!result" class="h-64" />
    <template v-else>
      <p class="text-gray500-small" aria-live="polite">총 {{ result.totalElements }}건</p>
      <UiEmptyState
        v-if="result.content.length === 0"
        class="card-white-base mt-2 p-10"
        :image="characterClipboard"
        :title="emptyTitle"
        :description="emptyDescription"
      />
      <ul v-else class="mt-2 grid gap-3" :aria-busy="status === 'loading'">
        <li v-for="match in result.content" :key="match.id">
          <MatchCard :match="match" :to="linkOf(match)" :regions="regions" />
          <slot name="actions" :match="match" />
        </li>
      </ul>
      <nav v-if="result.totalPages > 1" class="mt-4 flex items-center justify-center gap-3" aria-label="매칭 목록 페이지">
        <UiButton size="sm" variant="outline" :disabled="page === 0" @click="navigate({ page: String(page - 1) })">이전</UiButton>
        <span class="text-gray700-psm">{{ page + 1 }} / {{ result.totalPages }}</span>
        <UiButton size="sm" variant="outline" :disabled="page + 1 >= result.totalPages" @click="navigate({ page: String(page + 1) })">다음</UiButton>
      </nav>
    </template>
  </div>
</template>
