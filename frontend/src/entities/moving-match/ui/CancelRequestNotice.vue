<script setup lang="ts">
import { UiAlert } from '@naisa/ui'
import { computed } from 'vue'

import { formatDateTime } from '@/entities/partner'

import { matchSideLabels } from '../lib/labels'
import type { MatchSide, MovingMatch } from '../model/types'

/** 확정 뒤 취소 요청과 처리 상태. 보는 쪽에 따라 답을 기다리는지 답해야 하는지 알려 준다. */
const props = defineProps<{ request: NonNullable<MovingMatch['cancelRequest']>; viewer: MatchSide }>()
const mine = computed(() => props.request.requestedBy === props.viewer)
const other = computed(() => matchSideLabels[props.viewer === 'REQUESTER' ? 'COMPANY' : 'REQUESTER'])
const text = computed(() => {
  if (props.request.status === 'ACCEPTED') return '취소 요청에 동의해 매칭이 취소됐어요.'
  if (props.request.status === 'REJECTED') {
    return mine.value ? `${other.value}의 거절로 매칭이 그대로 유지돼요.` : `${other.value}의 취소 요청을 거절해 매칭이 그대로 유지돼요.`
  }
  return mine.value ? `취소를 요청하고 ${other.value}의 답을 기다리고 있어요. 동의하기 전까지 매칭은 유지돼요.`
    : `${other.value}에서 취소를 요청했어요. 내용을 확인하고 동의하거나 거절해 주세요.`
})
</script>

<template>
  <UiAlert :variant="request.status === 'PENDING' ? 'warning' : 'info'" data-testid="cancel-request">
    <p>{{ text }}</p>
    <p class="mt-1 break-words">사유: {{ request.reason }} · {{ formatDateTime(request.requestedAt) }}</p>
  </UiAlert>
</template>
