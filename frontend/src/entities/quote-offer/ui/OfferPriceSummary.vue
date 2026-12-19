<script setup lang="ts">
import { formatWon } from '../lib/labels'
import type { OfferPriceStats } from '../model/received'

/** 유효한 견적의 가격 요약. 어떤 견적으로 계산했는지 함께 밝힌다. */
defineProps<{ stats: OfferPriceStats }>()
</script>

<template>
  <section class="card-white-base p-5" aria-labelledby="offer-stats-title">
    <h2 id="offer-stats-title" class="text-black-h3">견적 가격 요약</h2>
    <p v-if="stats.validCount === 0" class="mt-2 text-gray700-psm" data-testid="offer-stats-empty">지금 유효한 견적이 없어 최저가와 평균을 계산할 수 없어요.</p>
    <template v-else>
      <dl class="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-3" data-testid="offer-stats">
        <div v-for="item in [{ label: '최저가', won: stats.minWon }, { label: '평균', won: stats.averageWon }, { label: '최고가', won: stats.maxWon }]" :key="item.label">
          <dt class="text-gray500-small">{{ item.label }}</dt>
          <dd class="text-black-h2">{{ formatWon(item.won ?? 0) }}</dd>
        </div>
      </dl>
      <p class="mt-3 text-gray500-small">지금 유효한 견적 {{ stats.validCount }}개의 확정 총액 기준이에요. 만료·마감·철회한 견적과 조건부 추가 비용은 빠져 있어요.</p>
    </template>
  </section>
</template>
