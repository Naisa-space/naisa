<script setup lang="ts">
import { computed } from 'vue'

import { formatDateTime } from '@/entities/partner'

import type { MovingMatch } from '../model/types'

/** 선택 → 확정 → 진행 → 완료. 지난 단계에는 처리한 시각을 보여 준다. */
const props = defineProps<{ match: MovingMatch }>()
const steps = computed(() => [
  { label: '업체 선택', at: props.match.selectedAt },
  { label: '매칭 확정', at: props.match.confirmedAt },
  { label: '이사 진행', at: props.match.startedAt },
  { label: '이사 완료', at: props.match.completedAt },
])
const current = computed(() => steps.value.filter((step) => step.at).length - 1)
</script>

<template>
  <ol class="card-white-base grid grid-cols-2 gap-4 p-5 sm:grid-cols-4" aria-label="이사 진행 단계" data-testid="match-progress">
    <li
      v-for="(step, index) in steps" :key="step.label" :aria-current="index === current ? 'step' : undefined"
      class="border-t-4 pt-2" :class="step.at ? 'border-evergreen' : 'border-gray200'"
    >
      <span class="block text-sm" :class="step.at ? 'font-bold text-evergreen' : 'text-gray500'">{{ step.label }}</span>
      <span class="block text-gray500-small">{{ step.at ? formatDateTime(step.at) : '예정' }}</span>
    </li>
  </ol>
</template>
