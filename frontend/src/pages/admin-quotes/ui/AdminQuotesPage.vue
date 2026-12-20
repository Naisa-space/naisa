<script setup lang="ts">
import { UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import { computed } from 'vue'

import {
  AdminFailureAlert,
  AdminOfferTable,
  AdminPager,
  AdminSearchForm,
  CompanyFilterNotice,
  fetchAdminQuoteOffers,
  fetchAdminQuoteRequests,
  pickOption,
  useAdminLoad,
  useAdminQuery,
} from '@/entities/admin'
import { offerStateLabels } from '@/entities/quote-offer'
import { quoteStatusLabels } from '@/entities/quote-request'

import QuoteRequestTable from './QuoteRequestTable.vue'

/** 전체 견적 요청과 업체의 제출 현황. 관리자는 조회만 한다. */
const { text, page, common, filter, goPage } = useAdminQuery()

type View = 'requests' | 'offers'
const views: { value: View; label: string }[] = [
  { value: 'requests', label: '견적 요청' },
  { value: 'offers', label: '업체 제출' },
]
const requestStatuses = ['OPEN', 'CLOSED', 'MATCHED', 'CANCELLED'] as const
const offerStates = ['VALID', 'EXPIRED', 'WITHDRAWN', 'MATCHED', 'CLOSED'] as const

const view = computed<View>({
  get: () => (text('view') === 'offers' ? 'offers' : 'requests'),
  // 두 목록은 상태 값이 달라 상태 조건은 함께 지운다.
  set: (value) => void filter({ view: value === 'requests' ? undefined : value, status: undefined }),
})
const status = computed<string>({
  get: () => pickOption<string>(text('status'), view.value === 'requests' ? requestStatuses : offerStates) ?? 'ALL',
  set: (value) => void filter({ status: value === 'ALL' ? undefined : value }),
})
const statusOptions = computed<{ value: string; label: string }[]>(() => [
  { value: 'ALL', label: '전체' },
  ...(view.value === 'requests'
    ? requestStatuses.map((value) => ({ value, label: quoteStatusLabels[value] }))
    : offerStates.map((value) => ({ value, label: offerStateLabels[value] }))),
])

const { data, failure, loading, load } = useAdminLoad(
  () => ({ view: view.value, status: text('status'), common: common.value }),
  async (query) => query.view === 'requests'
    ? { view: 'requests' as const, page: await fetchAdminQuoteRequests({ ...query.common, status: pickOption(query.status, requestStatuses) }) }
    : { view: 'offers' as const, page: await fetchAdminQuoteOffers({ ...query.common, state: pickOption(query.status, offerStates) }) },
)
/** 다른 목록으로 바꾸는 동안 이전 목록의 행을 보이지 않는다. */
const shown = computed(() => (data.value?.view === view.value ? data.value : null))
</script>

<template>
  <section aria-labelledby="admin-quotes-title">
    <h1 id="admin-quotes-title" class="text-black-h1">견적 현황</h1>
    <p class="mt-2 text-gray700-sub">게시된 견적 요청과 업체가 낸 견적을 조회해요. 작성 중인 요청은 보이지 않아요.</p>
    <div class="mt-6 grid grid-cols-1 gap-3">
      <div class="flex flex-wrap gap-3">
        <UiSegmentedControl v-model="view" label="현황 종류" :options="views" />
        <div class="max-w-full overflow-x-auto"><UiSegmentedControl v-model="status" label="상태" :options="statusOptions" /></div>
      </div>
      <AdminSearchForm
        :period-label="view === 'requests' ? '게시한 날' : '처음 제출한 날'" placeholder="업체명·번호"
        :from="common.from" :to="common.to" :q="common.q" @search="filter"
      />
    </div>
    <CompanyFilterNotice v-if="common.companyId" :company-id="common.companyId" @clear="filter({ companyId: undefined })" />

    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="견적 현황" @retry="load" />
    <UiSkeleton v-else-if="!shown" class="mt-6 h-64" role="status" aria-label="견적 현황을 불러오는 중" />
    <template v-else>
      <p class="mt-6 text-gray500-small" aria-live="polite" data-testid="total">총 {{ shown.page.totalElements }}건</p>
      <div class="card-white-base mt-2 overflow-x-auto" :aria-busy="loading">
        <QuoteRequestTable v-if="shown.view === 'requests'" :rows="shown.page.content" />
        <AdminOfferTable v-else :rows="shown.page.content" show-request empty-text="조건에 맞는 견적이 없어요." />
      </div>
      <AdminPager :page="page" :total-pages="shown.page.totalPages" label="견적 현황" @go="goPage" />
    </template>
  </section>
</template>
