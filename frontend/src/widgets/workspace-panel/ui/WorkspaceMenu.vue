<script setup lang="ts">
import { Armchair, ClipboardList, History, Package, Recycle } from '@lucide/vue'
import type { RouteLocationRaw } from 'vue-router'

import type { PanelName } from '../model/types'

/** 이삿짐 목록·이사 견적은 서버 프로젝트에서만 별도 화면으로 연다. 없으면 `준비 중`으로 둔다. */
const { movingInventoryTo, quoteRequestsTo } = defineProps<{
  movingInventoryTo?: RouteLocationRaw
  quoteRequestsTo?: RouteLocationRaw
}>()
const panel = defineModel<PanelName>({ required: true })

/** 처분은 확장 범위라 자리만 보여 준다(docs/02_MVP_SCOPE.md). */
const items: { panel?: PanelName; link?: 'moving' | 'quote'; label: string; icon: typeof Armchair }[] = [
  { panel: 'placement', label: '가구 배치', icon: Armchair },
  { panel: 'history', label: '버전 기록', icon: History },
  { link: 'moving', label: '이삿짐 목록', icon: Package },
  { link: 'quote', label: '이사 견적', icon: ClipboardList },
  { label: '처분 목록', icon: Recycle },
]
const itemClass =
  'relative flex min-h-16 flex-1 flex-col items-center justify-center gap-1 rounded-input px-1 py-2 text-xs font-medium whitespace-nowrap text-gray700 -outline-offset-2 disabled:cursor-not-allowed disabled:text-gray500 aria-[current]:bg-green50 aria-[current]:font-bold aria-[current]:text-evergreen lg:flex-none lg:aria-[current]:before:absolute lg:aria-[current]:before:inset-y-3 lg:aria-[current]:before:-left-2 lg:aria-[current]:before:w-1 lg:aria-[current]:before:rounded-r-full lg:aria-[current]:before:bg-evergreen'
</script>

<template>
  <nav
    aria-label="작업 메뉴"
    class="flex gap-1 border-gray200 bg-white p-2 max-lg:overflow-x-auto max-lg:border-t lg:w-menu lg:flex-col lg:border-r"
  >
    <template v-for="item in items" :key="item.label">
      <RouterLink
        v-if="(item.link === 'moving' && movingInventoryTo) || (item.link === 'quote' && quoteRequestsTo)"
        :to="(item.link === 'moving' ? movingInventoryTo : quoteRequestsTo)!"
        :class="itemClass"
      >
        <component :is="item.icon" class="size-5" aria-hidden="true" />
        {{ item.label }}
      </RouterLink>
      <button
        v-else
        type="button"
        :disabled="!item.panel"
        :aria-current="item.panel && item.panel === panel ? 'true' : undefined"
        :class="itemClass"
        @click="item.panel && (panel = item.panel)"
      >
        <component :is="item.icon" class="size-5" aria-hidden="true" />
        {{ item.label }}
        <span v-if="!item.panel" class="text-[10px] leading-3">준비 중</span>
      </button>
    </template>
  </nav>
</template>
