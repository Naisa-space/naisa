<script setup lang="ts">
import { formatDateTime } from '@/entities/partner'

import { matchEventLabels, matchSideLabels } from '../lib/labels'
import type { MatchEvent } from '../model/types'

/** 매칭 처리 이력. 연락처 같은 민감 정보는 이력에 없다. */
defineProps<{ history: MatchEvent[] }>()
</script>

<template>
  <section class="card-white-base p-5" aria-label="처리 이력">
    <h2 class="text-black-h3">처리 이력</h2>
    <ol class="mt-3 grid gap-2 text-gray700-psm" data-testid="match-history">
      <li v-for="(event, index) in history" :key="index" class="flex flex-wrap justify-between gap-x-3">
        <span class="min-w-0 break-words">
          {{ matchEventLabels[event.type] }} <span class="text-gray500-small">{{ event.actor ? matchSideLabels[event.actor] : '자동 처리' }}</span>
          <template v-if="event.reason"> · {{ event.reason }}</template>
        </span>
        <time class="text-gray500-small" :datetime="`${event.createdAt}Z`">{{ formatDateTime(event.createdAt) }}</time>
      </li>
    </ol>
  </section>
</template>
