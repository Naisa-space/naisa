<script setup lang="ts">
import { UiAlert } from '@naisa/ui'

import type { MatchState, MatchSummary } from '../model/types'

/** 이미 고른 업체가 있을 때의 안내. 이 동안에는 다른 업체를 고를 수 없다. */
defineProps<{ match: MatchSummary; to: string }>()
const texts: Partial<Record<MatchState, string>> = {
  PENDING: '업체를 선택하고 수락을 기다리고 있어요.',
  CONFIRMED: '업체와 이사 매칭이 확정됐어요.',
  CANCEL_PENDING: '업체와 확정한 매칭의 취소를 협의하고 있어요.',
  IN_PROGRESS: '업체와 이사를 진행하고 있어요.',
  COMPLETED: '업체와 이사를 마쳤어요.',
}
</script>

<template>
  <UiAlert :variant="match.state === 'CANCEL_PENDING' ? 'warning' : 'info'" data-testid="current-match">
    <strong>{{ match.companyName }}</strong> {{ texts[match.state] }}
    <template #action><RouterLink :to="to" class="text-evergreen-a">매칭 보기</RouterLink></template>
  </UiAlert>
</template>
