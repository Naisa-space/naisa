<script setup lang="ts">
import { UiBadge } from '@naisa/ui'

import { formatDateTime } from '@/entities/partner'
import { codeLabel, formatRemaining, formatWon } from '@/entities/quote-offer'
import { preferredTimeLabels } from '@/entities/quote-request'

import { matchEndTexts, matchStateBadges, matchStateLabels } from '../lib/labels'
import type { MatchSummary } from '../model/types'

/** 매칭 한 줄. 사용자 목록은 업체 이름을, 업체 목록은 이사 구간을 앞세운다. */
defineProps<{ match: MatchSummary; to: string; regions?: { code: string; label: string }[] }>()
</script>

<template>
  <RouterLink :to="to" class="card-white-base block p-5 hover:bg-gray100" :data-testid="`match-${match.id}`">
    <span class="flex flex-wrap items-baseline justify-between gap-2">
      <strong class="text-black-h4">
        <template v-if="match.projectId">{{ match.companyName }}</template>
        <template v-else>{{ codeLabel(regions, match.fromRegion) }} → {{ codeLabel(regions, match.toRegion) }}</template>
      </strong>
      <strong class="text-black-h4">{{ formatWon(match.totalWon) }}</strong>
    </span>
    <span class="mt-2 flex flex-wrap items-center gap-2 text-gray700-psm">
      <UiBadge :variant="matchStateBadges[match.state]">{{ matchStateLabels[match.state] }}</UiBadge>
      이사일 {{ match.moveDate }} · {{ preferredTimeLabels[match.preferredTime] }}
      <template v-if="match.projectId"> · {{ codeLabel(regions, match.fromRegion) }} → {{ codeLabel(regions, match.toRegion) }}</template>
    </span>
    <span class="mt-1 block text-gray500-small">
      <template v-if="match.projectName">{{ match.projectName }} · </template>선택 {{ formatDateTime(match.selectedAt) }}
      <template v-if="match.state === 'PENDING'"> · 답변 기한 {{ formatDateTime(match.offerValidUntil) }} {{ formatRemaining(match.offerValidUntil) }}</template>
      <template v-else-if="match.closeReason"> · {{ matchEndTexts[match.closeReason] }}</template>
      <template v-else-if="match.confirmedAt"> · 확정 {{ formatDateTime(match.confirmedAt) }}</template>
    </span>
  </RouterLink>
</template>
