<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiSkeleton } from '@naisa/ui'
import { computed } from 'vue'

import { AdminFailureAlert, fetchAdminMatch, useAdminLoad, useCodeLabels } from '@/entities/admin'
import { matchEndTexts, MatchHistory, matchSideLabels, matchStateBadges, matchStateLabels } from '@/entities/moving-match'
import { formatDateTime } from '@/entities/partner'
import { formatWon } from '@/entities/quote-offer'

/** 매칭 상세. 고객 이름·연락처·주소는 서버가 주지 않는다. */
const props = defineProps<{ matchId: string }>()
const codes = useCodeLabels()
const { data, failure, load } = useAdminLoad(() => Number(props.matchId), fetchAdminMatch, true)
const match = computed(() => data.value?.match)
const times = computed(() => match.value && [
  { label: '업체 선택', at: match.value.selectedAt },
  { label: '매칭 확정', at: match.value.confirmedAt },
  { label: '이사 시작', at: match.value.startedAt },
  { label: '이사 완료', at: match.value.completedAt },
  { label: '종료', at: match.value.closedAt },
].filter(({ at }) => at))
</script>

<template>
  <section aria-labelledby="admin-match-title">
    <RouterLink to="/admin/matches" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 매칭 현황
    </RouterLink>
    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="매칭" @retry="load" />
    <UiSkeleton v-else-if="!data || !match" class="mt-6 h-80" role="status" aria-label="매칭을 불러오는 중" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="admin-match-title" class="text-black-h1">매칭 #{{ match.id }}</h1>
        <UiBadge :variant="matchStateBadges[match.state]" data-testid="match-state">{{ matchStateLabels[match.state] }}</UiBadge>
      </header>
      <UiAlert v-if="match.closeReason" variant="info" class="mt-4">
        {{ matchEndTexts[match.closeReason] }}
        <template v-if="data.rejectReason"> 거절 사유: {{ data.rejectReason }}</template>
      </UiAlert>
      <UiAlert v-if="data.cancelRequest?.status === 'PENDING'" variant="warning" class="mt-4">
        {{ matchSideLabels[data.cancelRequest.requestedBy] }} 쪽에서 취소를 요청했어요. 사유: {{ data.cancelRequest.reason }}
      </UiAlert>

      <div class="mt-6 grid gap-4 lg:grid-cols-2">
        <section class="card-white-base p-6" aria-labelledby="match-info-title">
          <h2 id="match-info-title" class="text-black-h3">매칭 정보</h2>
          <dl class="mt-3 grid gap-2 text-gray700-psm">
            <div>
              <dt class="text-gray500-small">견적 요청</dt>
              <dd><RouterLink :to="`/admin/quotes/${match.requestId}`" class="text-evergreen-a">요청 #{{ match.requestId }}</RouterLink> · 견적 #{{ match.offerId }}</dd>
            </div>
            <div>
              <dt class="text-gray500-small">업체</dt>
              <dd><RouterLink :to="`/admin/applications/${match.companyId}`" class="text-evergreen-a">{{ match.companyName }}</RouterLink></dd>
            </div>
            <div><dt class="text-gray500-small">선택한 견적 총액</dt><dd>{{ formatWon(match.totalWon) }}</dd></div>
            <div><dt class="text-gray500-small">이사</dt><dd>{{ codes.region(match.fromRegion) }} → {{ codes.region(match.toRegion) }} · {{ codes.moveType(match.moveType) }}</dd></div>
            <div><dt class="text-gray500-small">이사일</dt><dd>{{ match.moveDate }}</dd></div>
          </dl>
        </section>
        <section class="card-white-base p-6" aria-labelledby="match-times-title">
          <h2 id="match-times-title" class="text-black-h3">진행 시각</h2>
          <dl class="mt-3 grid gap-2 text-gray700-psm">
            <div v-for="time in times" :key="time.label">
              <dt class="text-gray500-small">{{ time.label }}</dt><dd>{{ formatDateTime(time.at) }}</dd>
            </div>
          </dl>
        </section>
      </div>
      <MatchHistory class="mt-4" :history="data.history" />
    </template>
  </section>
</template>
