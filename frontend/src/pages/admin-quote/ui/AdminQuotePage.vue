<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiBadge, UiSkeleton } from '@naisa/ui'

import {
  AdminFailureAlert,
  AdminOfferTable,
  fetchAdminQuoteRequest,
  quoteStatusBadges,
  useAdminLoad,
  useCodeLabels,
} from '@/entities/admin'
import { formatDateTime } from '@/entities/partner'
import { parkingLabels, preferredTimeLabels, type QuoteSiteCondition, quoteStatusLabels } from '@/entities/quote-request'

/** 견적 요청 상세. 요청자와 주소, 요청 사항은 서버가 주지 않는다. */
const props = defineProps<{ requestId: string }>()
const codes = useCodeLabels()
const { data: quote, failure, load } = useAdminLoad(() => Number(props.requestId), fetchAdminQuoteRequest, true)

const site = ({ floor, elevator, parking }: QuoteSiteCondition): string => [
  floor === null ? '' : `${floor}층`,
  elevator === null ? '' : elevator ? '엘리베이터 있음' : '엘리베이터 없음',
  parking === null ? '' : parkingLabels[parking],
].filter(Boolean).join(' · ')
</script>

<template>
  <section aria-labelledby="admin-quote-title">
    <RouterLink to="/admin/quotes" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 견적 현황
    </RouterLink>
    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="견적 요청" @retry="load" />
    <UiSkeleton v-else-if="!quote" class="mt-6 h-80" role="status" aria-label="견적 요청을 불러오는 중" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="admin-quote-title" class="text-black-h1">견적 요청 #{{ quote.id }}</h1>
        <UiBadge :variant="quoteStatusBadges[quote.status]" data-testid="quote-status">{{ quoteStatusLabels[quote.status] }}</UiBadge>
      </header>
      <p v-if="quote.previousRequestId" class="mt-2 text-gray700-psm">
        다시 올린 요청이에요. 이전 요청:
        <RouterLink :to="`/admin/quotes/${quote.previousRequestId}`" class="text-evergreen-a">#{{ quote.previousRequestId }}</RouterLink>
      </p>

      <div class="mt-6 grid gap-4 lg:grid-cols-2">
        <section class="card-white-base p-6" aria-labelledby="move-title">
          <h2 id="move-title" class="text-black-h3">이사 조건</h2>
          <dl class="mt-3 grid gap-2 text-gray700-psm">
            <div><dt class="text-gray500-small">출발</dt><dd>{{ codes.region(quote.fromRegion) }} · {{ site(quote.originCondition) }}</dd></div>
            <div><dt class="text-gray500-small">도착</dt><dd>{{ codes.region(quote.toRegion) }} · {{ site(quote.destinationCondition) }}</dd></div>
            <div><dt class="text-gray500-small">이사일</dt><dd>{{ quote.schedule.moveDate }} · {{ preferredTimeLabels[quote.schedule.preferredTime] }}</dd></div>
            <div><dt class="text-gray500-small">이사 유형</dt><dd>{{ [codes.moveType(quote.services.moveType), ...quote.services.serviceOptions.map(codes.service)].join(' · ') }}</dd></div>
          </dl>
        </section>
        <section class="card-white-base p-6" aria-labelledby="progress-title">
          <h2 id="progress-title" class="text-black-h3">모집</h2>
          <dl class="mt-3 grid gap-2 text-gray700-psm">
            <div><dt class="text-gray500-small">게시</dt><dd>{{ formatDateTime(quote.publishedAt) }}</dd></div>
            <div><dt class="text-gray500-small">모집 마감</dt><dd>{{ formatDateTime(quote.closesAt) }}</dd></div>
            <div v-if="quote.cancelledAt"><dt class="text-gray500-small">취소</dt><dd>{{ formatDateTime(quote.cancelledAt) }}</dd></div>
            <div><dt class="text-gray500-small">첨부</dt><dd>이삿짐 목록 {{ quote.includeInventory ? '있음' : '없음' }} · 배치도 {{ quote.attachLayout ? '있음' : '없음' }}</dd></div>
          </dl>
        </section>
      </div>

      <section class="mt-6" aria-labelledby="offers-title">
        <h2 id="offers-title" class="text-black-h3">받은 견적 {{ quote.offers.length }}건</h2>
        <div class="card-white-base mt-2 overflow-x-auto">
          <AdminOfferTable :rows="quote.offers" empty-text="아직 견적을 낸 업체가 없어요." />
        </div>
      </section>
    </template>
  </section>
</template>
