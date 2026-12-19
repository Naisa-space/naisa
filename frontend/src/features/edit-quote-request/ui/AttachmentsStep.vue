<script setup lang="ts">
import { Building2, Layers, Package } from '@lucide/vue'
import { UiAlert, UiBadge, UiSkeleton } from '@naisa/ui'
import { onMounted, ref } from 'vue'

import { formatDimensions, formatVolume } from '@/entities/moving-inventory'
import {
  fetchQuoteInventory,
  fetchQuoteLayout,
  fetchQuoteTargets,
  type QuoteInventory,
  type QuoteLayout,
  type QuoteTargets,
} from '@/entities/quote-request'

import type { QuoteForm } from '../model/quoteForm'

/**
 * 5단계: 첨부 확인. 이사 대상 이삿짐과 지금 배치를 미리 보고, 게시하면 그 시점 값으로 고정된다고 알린다.
 * 첨부 여부를 바꾸면 바로 저장하고(서버는 첨부한 것만 돌려준다) 미리보기를 다시 읽는다.
 */
const props = defineProps<{ projectId: number; requestId: number; save: () => Promise<boolean> }>()
const form = defineModel<QuoteForm>({ required: true })
const inventory = ref<QuoteInventory | null>(null)
const layout = ref<QuoteLayout | null>(null)
const targets = ref<QuoteTargets | null>(null)
const status = ref<'loading' | 'ready' | 'error'>('loading')

async function load(): Promise<void> {
  status.value = 'loading'
  try {
    ;[inventory.value, layout.value, targets.value] = await Promise.all([
      fetchQuoteInventory(props.projectId, props.requestId),
      fetchQuoteLayout(props.projectId, props.requestId),
      fetchQuoteTargets(props.projectId, props.requestId),
    ])
    status.value = 'ready'
  } catch {
    status.value = 'error'
  }
}
onMounted(load)

async function toggle(key: 'includeInventory' | 'attachLayout', value: boolean): Promise<void> {
  form.value = { ...form.value, [key]: value }
  if (await props.save()) await load()
}

const furnitureCount = (value: QuoteLayout) => value.pages.reduce((sum, page) => sum + page.furniture.length, 0)
</script>

<template>
  <div class="grid gap-4">
    <UiAlert variant="info">게시하면 지금 이삿짐 목록과 배치도가 그 시점 그대로 고정돼요. 이후 원본을 고쳐도 보낸 내용은 바뀌지 않아요.</UiAlert>
    <UiSkeleton v-if="status === 'loading' && !inventory && !layout" class="h-48" />
    <UiAlert v-else-if="status === 'error'" variant="danger">첨부 내용을 불러오지 못했어요.</UiAlert>

    <section class="rounded-input border border-gray200 p-4" aria-labelledby="attach-inventory-title">
      <label class="flex items-center justify-between gap-3">
        <span id="attach-inventory-title" class="flex items-center gap-2 text-black-h4">
          <Package class="size-5" aria-hidden="true" /> 이삿짐 목록 첨부
        </span>
        <input type="checkbox" class="size-5 accent-evergreen" :checked="form.includeInventory" aria-label="이삿짐 목록 첨부"
          @change="toggle('includeInventory', ($event.target as HTMLInputElement).checked)" />
      </label>
      <template v-if="form.includeInventory && inventory">
        <p class="mt-2 text-gray700-psm" data-testid="attach-inventory-summary">
          이사 대상 {{ inventory.items.length }}개 · 예상 {{ formatVolume(inventory.summary.totalVolumeM3) }}
          <template v-if="inventory.summary.unestimatedCount > 0"> · 미산정 {{ inventory.summary.unestimatedCount }}개</template>
        </p>
        <ul class="mt-2 grid gap-1 text-gray700-psm">
          <li v-for="item in inventory.items.slice(0, 8)" :key="item.id" class="flex justify-between gap-2">
            <span>{{ item.name }} ×{{ item.quantity }} <span class="text-gray500-small">{{ formatDimensions(item) }}</span></span>
            <span v-if="item.volumeM3 !== null">{{ formatVolume(item.volumeM3) }}</span>
            <UiBadge v-else variant="danger">미산정</UiBadge>
          </li>
        </ul>
        <UiAlert v-if="inventory.items.length === 0" variant="warning" class="mt-2">
          이사 대상 이삿짐이 없어요. 이삿짐을 추가하거나 첨부를 꺼 주세요.
        </UiAlert>
        <RouterLink :to="`/work-spaces/${projectId}/moving-items`" class="mt-2 inline-block text-evergreen-a text-sm">이삿짐 목록 고치기</RouterLink>
      </template>
    </section>

    <section class="rounded-input border border-gray200 p-4" aria-labelledby="attach-layout-title">
      <label class="flex items-center justify-between gap-3">
        <span id="attach-layout-title" class="flex items-center gap-2 text-black-h4">
          <Layers class="size-5" aria-hidden="true" /> 배치도 첨부
        </span>
        <input type="checkbox" class="size-5 accent-evergreen" :checked="form.attachLayout" aria-label="배치도 첨부"
          @change="toggle('attachLayout', ($event.target as HTMLInputElement).checked)" />
      </label>
      <p v-if="form.attachLayout && layout" class="mt-2 text-gray700-psm" data-testid="attach-layout-summary">
        페이지 {{ layout.pageCount }}개 · 방 {{ layout.pages.reduce((sum, page) => sum + page.rooms.length, 0) }}개 ·
        가구 {{ furnitureCount(layout) }}개 — 게시할 때 저장 버전으로 고정돼요.
      </p>
    </section>

    <section v-if="targets" class="rounded-input border border-gray200 p-4" aria-labelledby="attach-targets-title">
      <h3 id="attach-targets-title" class="flex items-center gap-2 text-black-h4">
        <Building2 class="size-5" aria-hidden="true" /> 견적을 받을 수 있는 업체
      </h3>
      <p class="mt-2 text-gray700-psm" data-testid="target-count">
        <template v-if="targets.regionCode">출발지 지역 기준 {{ targets.count }}곳이 이 요청을 받을 수 있어요.</template>
        <template v-else>출발지 주소를 입력하면 받을 수 있는 업체 수를 알려 드려요.</template>
      </p>
    </section>
  </div>
</template>
