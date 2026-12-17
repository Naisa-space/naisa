<script setup lang="ts">
import { UiBadge } from '@naisa/ui'
import { computed } from 'vue'

import { formatVolume, type MovingInventory, type MovingSummary } from '@/entities/moving-inventory'
import { describeFilter, isFiltered, type MovingFilter, scopeSummary } from '@/features/filter-moving-items'

/**
 * 서버가 계산한 예상 부피(m³)를 보여 준다. 화면은 값을 더하지 않고 표시할 때만 소수 둘째 자리로 반올림한다.
 * 필터를 고르면 전체 기준 요약 옆에 선택 범위 기준 요약을 따로 보여 준다.
 */
const props = defineProps<{ inventory: MovingInventory; filter: MovingFilter }>()
const emit = defineEmits<{ selectRoom: [roomKey: string] }>()

const filtered = computed(() => isFiltered(props.filter))
const scope = computed(() => scopeSummary(props.inventory, props.filter))
const scopeName = computed(() => describeFilter(props.inventory, props.filter))
const roomRows = computed(() => props.inventory.rooms.filter((room) => room.summary.itemCount > 0))

const counts = (summary: MovingSummary) =>
  `이사 대상 ${summary.includedCount}개 · 제외 ${summary.excludedCount}개`
</script>

<template>
  <section aria-labelledby="moving-volume-title" class="grid gap-4">
    <h2 id="moving-volume-title" class="sr-only">예상 부피 요약</h2>
    <div class="grid gap-4" :class="filtered ? 'md:grid-cols-2' : ''">
      <article class="card-white-base p-5" aria-label="전체 기준 예상 부피">
        <p class="flex items-center gap-2 text-gray700-label">
          전체 예상 부피
          <UiBadge variant="role">전체 기준</UiBadge>
        </p>
        <p class="mt-2 text-black-h1" data-testid="total-volume">{{ formatVolume(inventory.summary.totalVolumeM3) }}</p>
        <p class="mt-1 text-gray500-small">{{ counts(inventory.summary) }}</p>
        <p v-if="inventory.summary.unestimatedCount > 0" class="mt-2 text-xs text-orange700-warning">
          치수가 없는 미산정 품목 {{ inventory.summary.unestimatedCount }}개는 합계에서 빠져 있어요.
        </p>
      </article>

      <article v-if="filtered" class="card-white-base border-evergreen p-5" aria-label="선택 범위 기준 예상 부피">
        <p class="flex flex-wrap items-center gap-2 text-gray700-label">
          {{ scopeName }} 예상 부피
          <UiBadge variant="confirmed">선택 범위 기준</UiBadge>
        </p>
        <template v-if="scope">
          <p class="mt-2 text-black-h1" data-testid="scope-volume">{{ formatVolume(scope.totalVolumeM3) }}</p>
          <p class="mt-1 text-gray500-small">{{ counts(scope) }}</p>
          <p v-if="scope.unestimatedCount > 0" class="mt-2 text-xs text-orange700-warning">
            이 범위의 미산정 품목 {{ scope.unestimatedCount }}개는 합계에서 빠져 있어요.
          </p>
        </template>
        <p v-else class="mt-2 text-gray700-psm">선택한 범위의 품목이 없어요.</p>
      </article>
    </div>

    <article v-if="roomRows.length > 0" class="card-white-base p-5" aria-labelledby="moving-room-volume-title">
      <h3 id="moving-room-volume-title" class="flex items-center gap-2 text-black-h4">
        방별 예상 부피
        <span class="text-gray500-small font-normal">전체 기준 · 방을 누르면 목록이 그 방으로 바뀌어요</span>
      </h3>
      <ul class="mt-3 grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
        <li v-for="room in roomRows" :key="room.roomKey">
          <button
            type="button"
            class="flex w-full items-center justify-between gap-3 rounded-input border border-gray200 px-3 py-2 text-left hover:bg-gray100 aria-pressed:border-evergreen aria-pressed:bg-green50"
            :aria-pressed="filter.roomKey === room.roomKey"
            @click="emit('selectRoom', room.roomKey)"
          >
            <span class="min-w-0">
              <span class="block truncate text-black-psm font-medium">{{ room.roomName }}</span>
              <span class="text-gray500-small">
                {{ room.summary.includedCount }}개 대상<template v-if="room.summary.unestimatedCount > 0">
                  · 미산정 {{ room.summary.unestimatedCount }}개</template>
              </span>
            </span>
            <span class="shrink-0 text-evergreen-num">{{ formatVolume(room.summary.totalVolumeM3) }}</span>
          </button>
        </li>
      </ul>
    </article>
    <p class="text-gray500-small">
      예상 부피 = 가로 × 깊이 × 높이 × 수량(mm → m³). 이사 대상이고 치수가 모두 있는 품목만 더하며, 표시할 때 소수 둘째 자리로 반올림해요.
    </p>
  </section>
</template>
