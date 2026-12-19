<script setup lang="ts">
import { computed } from 'vue'

import type { PartnerOptions } from '@/entities/partner'
import { codeLabel, type PartnerRequestDetail } from '@/entities/quote-offer'
import { parkingLabels, preferredTimeLabels } from '@/entities/quote-request'

type MoveTerms = Pick<
  PartnerRequestDetail,
  'fromRegion' | 'toRegion' | 'originCondition' | 'destinationCondition' | 'schedule' | 'services' | 'memo'
>
/** 이사 조건. 주소는 시·도까지만 있다. 견적 요청과 매칭 화면이 함께 쓴다. */
const props = defineProps<{ request: MoveTerms; options: PartnerOptions | null }>()
const floor = (value: number | null) => (value === null ? '-' : value < 0 ? `지하 ${-value}층` : `${value}층`)
const places = computed(() => [
  { label: '출발지', region: props.request.fromRegion, condition: props.request.originCondition },
  { label: '도착지', region: props.request.toRegion, condition: props.request.destinationCondition },
])
</script>

<template>
  <dl class="grid gap-4 text-gray700-psm sm:grid-cols-2">
    <div v-for="place in places" :key="place.label">
      <dt class="text-black-h4">{{ place.label }}</dt>
      <dd class="mt-1">{{ codeLabel(options?.regions, place.region) }}</dd>
      <dd>
        {{ floor(place.condition.floor) }} · 엘리베이터 {{ place.condition.elevator ? '사용 가능' : '없음·사용 불가' }} ·
        주차 {{ place.condition.parking ? parkingLabels[place.condition.parking].replace(/^주차 /, '') : '-' }}
      </dd>
    </div>
    <div>
      <dt class="text-black-h4">이사 일정</dt>
      <dd class="mt-1">{{ request.schedule.moveDate }} · {{ preferredTimeLabels[request.schedule.preferredTime] }}</dd>
    </div>
    <div>
      <dt class="text-black-h4">이사 유형·요청 서비스</dt>
      <dd class="mt-1">{{ codeLabel(options?.moveTypes, request.services.moveType) }}</dd>
      <dd>{{ request.services.serviceOptions.map((code) => codeLabel(options?.serviceOptions, code)).join(', ') || '부가 서비스 없음' }}</dd>
    </div>
    <div v-if="request.memo" class="sm:col-span-2">
      <dt class="text-black-h4">요청 사항</dt>
      <dd class="mt-1 break-words whitespace-pre-line">{{ request.memo }}</dd>
    </div>
  </dl>
</template>
