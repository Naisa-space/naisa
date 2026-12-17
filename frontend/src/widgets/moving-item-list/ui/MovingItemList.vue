<script setup lang="ts">
import { UiBadge } from '@naisa/ui'
import { computed } from 'vue'

import {
  formatDimensions,
  formatVolume,
  type MovingItem,
  type MovingRoomGroup,
  movingKindLabels,
  movingSourceLabels,
} from '@/entities/moving-inventory'

/** 방별 이삿짐 목록. 방 순서와 방 이름은 서버 집계(`rooms`)를 그대로 따른다. */
const props = defineProps<{ rooms: MovingRoomGroup[]; items: MovingItem[] }>()

const sections = computed(() =>
  props.rooms
    .map((room) => ({ room, items: props.items.filter((item) => item.roomKey === room.roomKey) }))
    .filter((section) => section.items.length > 0),
)
</script>

<template>
  <div class="grid gap-4">
    <section
      v-for="{ room, items } in sections"
      :key="room.roomKey"
      class="card-white-base overflow-hidden"
      :aria-labelledby="`moving-room-${room.roomKey}`"
    >
      <header class="flex flex-wrap items-center justify-between gap-2 border-b border-gray200 px-5 py-3">
        <h3 :id="`moving-room-${room.roomKey}`" class="flex items-center gap-2 text-black-h4">
          {{ room.roomName }}
          <span class="text-gray500-small font-normal">{{ items.length }}개 품목</span>
          <UiBadge v-if="!room.unclassified && !room.available" variant="neutral">지금 배치에 없는 방</UiBadge>
        </h3>
        <slot name="room-meta" :room="room" />
      </header>
      <ul class="divide-y divide-gray200">
        <li
          v-for="item in items"
          :key="item.id"
          class="flex flex-wrap items-center gap-x-4 gap-y-2 px-5 py-3"
          :class="{ 'bg-gray100': !item.included }"
        >
          <div class="min-w-48 flex-1">
            <p class="flex flex-wrap items-center gap-2">
              <span class="text-black-p font-medium" :class="{ 'text-gray500': !item.included }">{{ item.name }}</span>
              <UiBadge :variant="item.source === 'OWNED_FURNITURE' ? 'owned' : 'planned'">
                {{ movingSourceLabels[item.source] }}
              </UiBadge>
              <UiBadge variant="neutral">{{ movingKindLabels[item.kind] }}</UiBadge>
              <UiBadge v-if="!item.included" variant="disposal">이사 제외</UiBadge>
            </p>
            <p class="mt-1 text-gray500-small">
              수량 {{ item.quantity }}개 · {{ formatDimensions(item) }}
            </p>
          </div>
          <div class="text-right">
            <slot name="volume" :item="item">
              <span v-if="item.volumeM3 !== null" class="text-evergreen-num">{{ formatVolume(item.volumeM3) }}</span>
              <UiBadge v-else variant="danger">미산정</UiBadge>
            </slot>
          </div>
          <div v-if="$slots.actions" class="flex items-center gap-1">
            <slot name="actions" :item="item" />
          </div>
        </li>
      </ul>
    </section>
  </div>
</template>
