<script setup lang="ts">
import { UiAlert, UiButton, UiEmptyState, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { type CompanyReview, ReviewCard, reviewErrorMessage, type ReviewPage } from '@/entities/company-review'

/** 업체 리뷰 목록(최근 순). 쪽 번호는 주소에 둔다. 리뷰마다 놓을 동작은 actions 슬롯으로 받는다. */
const props = defineProps<{
  fetcher: (page: number) => Promise<ReviewPage>
  emptyTitle: string
  emptyDescription: string
}>()
defineSlots<{ actions?(props: { review: CompanyReview }): unknown }>()
const route = useRoute()
const router = useRouter()
const result = ref<ReviewPage | null>(null)
const status = ref<'loading' | 'ready' | 'error'>('loading')
const error = ref('')
const page = computed(() => Math.max(0, Math.trunc(Number(route.query.page)) || 0))
const move = (next: number) => router.replace({ query: { ...route.query, page: next > 0 ? String(next) : undefined } })
let generation = 0
/** result가 어느 목록의 어느 쪽인지 */
let shown: { fetcher: typeof props.fetcher; page: number } | null = null

async function load(): Promise<void> {
  const current = ++generation
  const target = { fetcher: props.fetcher, page: page.value }
  status.value = 'loading'
  try {
    const loaded = await target.fetcher(target.page)
    if (current !== generation) return
    result.value = loaded
    shown = target
    status.value = 'ready'
    // 리뷰가 줄어 이 쪽이 없어졌으면 마지막 쪽을 보여 준다.
    if (loaded.content.length === 0 && page.value > 0) void move(Math.max(0, loaded.totalPages - 1))
  } catch (cause) {
    if (current !== generation) return
    // 같은 목록을 다시 읽다 실패했으면 작성 중인 답변을 잃지 않게 그대로 둔다.
    if (shown?.fetcher !== target.fetcher || shown.page !== target.page) result.value = null
    error.value = reviewErrorMessage(cause)
    status.value = 'error'
  }
}
watch([() => props.fetcher, page], load, { immediate: true })
/** 방금 바꾼 리뷰를 먼저 보여 주고 목록을 다시 읽는다. */
function replace(review: CompanyReview): void {
  if (result.value) result.value = { ...result.value, content: result.value.content.map((item) => (item.id === review.id ? review : item)) }
  void load()
}
defineExpose({ reload: load, replace })
</script>

<template>
  <div>
    <UiAlert v-if="status === 'error'" variant="danger" class="mb-4">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!result" class="h-64" />
    <template v-if="result">
      <p class="text-gray500-small" aria-live="polite">총 {{ result.totalElements }}건</p>
      <UiEmptyState
        v-if="result.totalElements === 0" class="card-white-base mt-2 p-10"
        :image="characterClipboard" :title="emptyTitle" :description="emptyDescription"
      />
      <ul v-else class="mt-2 grid gap-3" :aria-busy="status === 'loading'">
        <li v-for="review in result.content" :key="review.id">
          <ReviewCard :review="review">
            <template v-if="$slots.actions" #actions><slot name="actions" :review="review" /></template>
          </ReviewCard>
        </li>
      </ul>
      <nav v-if="result.totalPages > 1" class="mt-4 flex items-center justify-center gap-3" aria-label="리뷰 목록 페이지">
        <UiButton size="sm" variant="outline" :disabled="page === 0" @click="move(page - 1)">이전</UiButton>
        <span class="text-gray700-psm">{{ page + 1 }} / {{ result.totalPages }}</span>
        <UiButton size="sm" variant="outline" :disabled="page + 1 >= result.totalPages" @click="move(page + 1)">다음</UiButton>
      </nav>
    </template>
  </div>
</template>
