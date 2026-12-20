<script setup lang="ts">
import { UiAlert, UiSegmentedControl } from '@naisa/ui'
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { type CompanyReview, fetchPartnerReviews } from '@/entities/company-review'
import { usePartnerProfileStore } from '@/entities/partner'
import { AnswerReview } from '@/features/answer-review'
import { ReviewList } from '@/widgets/review-list'

/** 우리 업체가 받은 리뷰와 답변. 답변 여부는 주소에 두어 새로 고쳐도 유지한다. */
const store = usePartnerProfileStore()
const route = useRoute()
const router = useRouter()
const filters = [
  { value: 'all', label: '전체' },
  { value: 'waiting', label: '답변 전' },
  { value: 'answered', label: '답변 완료' },
]
const filter = computed({
  get: () => filters.find((item) => item.value === route.query.filter)?.value ?? 'all',
  set: (value) => void router.replace({ query: { filter: value === 'all' ? undefined : value } }),
})
const fetcher = computed(() => {
  const answered = filter.value === 'all' ? undefined : filter.value === 'answered'
  return (page: number) => fetchPartnerReviews({ answered, page })
})
const list = ref<InstanceType<typeof ReviewList> | null>(null)
const notice = ref<{ text: string; variant: 'success' | 'warning' } | null>(null)
function answered(review: CompanyReview): void {
  notice.value = { text: '답변을 저장했어요.', variant: 'success' }
  list.value?.replace(review)
}
function stale(text: string): void {
  notice.value = { text, variant: 'warning' }
  void list.value?.reload()
}
</script>

<template>
  <section aria-labelledby="partner-reviews-title">
    <h1 id="partner-reviews-title" class="text-black-h1">리뷰 관리</h1>
    <p class="mt-2 text-gray700-sub">
      이사를 마친 고객이 남긴 리뷰예요. 답변은 리뷰마다 하나를 쓸 수 있어요.
      <RouterLink v-if="store.profile" :to="`/partners/${store.profile.id}`" class="text-evergreen-a">고객에게 보이는 프로필</RouterLink>
    </p>
    <UiSegmentedControl v-model="filter" class="mt-6" label="답변 여부" :options="filters" />
    <UiAlert v-if="notice" :variant="notice.variant" class="mt-4" role="status" data-testid="review-notice">{{ notice.text }}</UiAlert>
    <ReviewList
      ref="list" class="mt-4" :fetcher="fetcher" empty-title="해당하는 리뷰가 없어요"
      empty-description="이사를 마친 고객이 리뷰를 쓰면 여기에 보여요."
    >
      <template #actions="{ review }">
        <AnswerReview :review="review" @answered="answered" @stale="stale" />
      </template>
    </ReviewList>
  </section>
</template>
