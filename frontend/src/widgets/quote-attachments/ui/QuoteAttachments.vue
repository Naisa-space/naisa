<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import type { PublicLayoutPage } from '@/entities/layout-share'
import { formatDimensions, formatVolume, movingKindLabels } from '@/entities/moving-inventory'
import { formatDateTime } from '@/entities/partner'
import {
  fetchPartnerRequestInventory,
  fetchPartnerRequestLayout,
  type PartnerRequestInventory,
  type PartnerRequestLayout,
} from '@/entities/quote-offer'

/** 게시 시점에 고정된 이삿짐과 배치도. 요청자가 원본을 고쳐도 이 내용은 바뀌지 않는다.
 * 배치도 그림은 다른 위젯이라 페이지가 layout 슬롯으로 넣는다. */
defineSlots<{ layout(props: { page: PublicLayoutPage }): unknown }>()
const props = defineProps<{
  requestId: number
  /** 배치도를 다른 경로로 읽을 때(확정된 매칭의 현장 배치도). 없으면 요청의 첨부를 읽는다. */
  layoutFetcher?: () => Promise<PartnerRequestLayout | null>
}>()
const inventory = ref<PartnerRequestInventory | null>(null)
const layout = ref<PartnerRequestLayout | null>(null)
const status = ref<'loading' | 'ready' | 'error'>('loading')
const pageId = ref('')
const page = computed(() => layout.value?.pages.find((item) => item.id === pageId.value))
let generation = 0

async function load(): Promise<void> {
  const current = ++generation
  status.value = 'loading'
  try {
    const [nextInventory, nextLayout] = await Promise.all([
      fetchPartnerRequestInventory(props.requestId),
      props.layoutFetcher?.() ?? fetchPartnerRequestLayout(props.requestId),
    ])
    if (current !== generation) return
    inventory.value = nextInventory
    layout.value = nextLayout
    pageId.value = nextLayout?.pages[0]?.id ?? ''
    status.value = 'ready'
  } catch {
    if (current === generation) status.value = 'error'
  }
}
watch(() => props.requestId, load, { immediate: true })
</script>

<template>
  <UiSkeleton v-if="status === 'loading'" class="h-64" />
  <UiAlert v-else-if="status === 'error'" variant="danger">
    첨부 내용을 불러오지 못했어요.
    <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
  </UiAlert>
  <div v-else class="grid gap-4">
    <section class="card-white-base p-5" aria-labelledby="attachment-inventory-title">
      <h2 id="attachment-inventory-title" class="text-black-h3">이삿짐 목록</h2>
      <p v-if="!inventory" class="mt-2 text-gray700-psm">요청자가 이삿짐 목록을 첨부하지 않았어요.</p>
      <template v-else>
        <p class="mt-2 text-gray700-psm" data-testid="partner-inventory-summary">
          품목 {{ inventory.summary.itemCount }}개 · 수량 {{ inventory.summary.totalQuantity }}개 · 예상 {{ formatVolume(inventory.summary.totalVolumeM3) }}
        </p>
        <UiAlert v-if="inventory.summary.unestimatedCount > 0" variant="warning" class="mt-2">
          치수가 없어 예상 부피에서 빠진 품목이 {{ inventory.summary.unestimatedCount }}개 있어요.
        </UiAlert>
        <div class="mt-3 max-h-96 overflow-auto">
          <table class="w-full min-w-[32rem] text-left text-sm">
            <thead class="border-b border-gray200 text-gray500-small">
              <tr><th class="py-2 pr-3">품목</th><th class="py-2 pr-3">방</th><th class="py-2 pr-3">수량</th><th class="py-2 pr-3">크기</th><th class="py-2">부피</th></tr>
            </thead>
            <tbody class="divide-y divide-gray200 text-gray700">
              <tr v-for="(item, index) in inventory.items" :key="index">
                <td class="py-2 pr-3">{{ item.name }} <span class="text-gray500-small">{{ movingKindLabels[item.kind] }}</span></td>
                <td class="py-2 pr-3">{{ item.roomName }}</td>
                <td class="py-2 pr-3">{{ item.quantity }}</td>
                <td class="py-2 pr-3">{{ formatDimensions(item) }}</td>
                <td class="py-2"><template v-if="item.volumeM3 !== null">{{ formatVolume(item.volumeM3) }}</template><UiBadge v-else variant="danger">미산정</UiBadge></td>
              </tr>
            </tbody>
          </table>
        </div>
        <p class="mt-3 text-gray500-small">{{ formatDateTime(inventory.capturedAt) }} 요청 게시 시점 기준이에요.</p>
      </template>
    </section>

    <section class="card-white-base p-5" aria-labelledby="attachment-layout-title">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <h2 id="attachment-layout-title" class="text-black-h3">{{ layoutFetcher ? '현장 배치도' : '배치도' }}</h2>
        <label v-if="layout && layout.pages.length > 1" class="flex items-center gap-2 text-gray700-label">
          공간
          <select v-model="pageId" class="input-white-base">
            <option v-for="item in layout.pages" :key="item.id" :value="item.id">{{ item.name }}</option>
          </select>
        </label>
      </div>
      <p v-if="!layout" class="mt-2 text-gray700-psm">요청자가 배치도를 첨부하지 않았어요.</p>
      <template v-else>
        <div v-if="page" class="mt-3" data-testid="partner-layout">
          <slot name="layout" :page="page" />
          <p class="mt-2 text-gray500-small">방 {{ page.rooms.length }}개 · 가구 {{ page.furniture.length }}개 · {{ formatDateTime(layout.pinnedAt) }} 저장 시점 기준이에요.</p>
        </div>
      </template>
    </section>
  </div>
</template>
