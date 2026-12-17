<script setup lang="ts">
import { UiButton, UiSegmentedControl } from '@naisa/ui'
import { computed, useId } from 'vue'

import { type MovingRoomGroup, movingKindLabels } from '@/entities/moving-inventory'

import { ALL, isFiltered, type MovingFilter } from '../model/filter'

const props = defineProps<{ rooms: MovingRoomGroup[] }>()
const filter = defineModel<MovingFilter>({ required: true })
const roomSelectId = useId()

const kindOptions = [
  { value: ALL, label: '전체' },
  { value: 'FURNITURE', label: movingKindLabels.FURNITURE },
  { value: 'BOX', label: movingKindLabels.BOX },
  { value: 'OTHER', label: movingKindLabels.OTHER },
] as const

/** 품목이 없는 지금 배치에 없는 방은 고를 이유가 없어 뺀다. 미분류는 항상 고를 수 있다. */
const roomOptions = computed(() =>
  props.rooms.filter((room) => room.unclassified || room.available || room.summary.itemCount > 0),
)

const roomKey = computed({
  get: () => filter.value.roomKey,
  set: (value: string) => (filter.value = { ...filter.value, roomKey: value }),
})
const kind = computed({
  get: () => filter.value.kind,
  set: (value: MovingFilter['kind']) => (filter.value = { ...filter.value, kind: value }),
})
</script>

<template>
  <div class="flex flex-wrap items-end gap-4" role="group" aria-label="이삿짐 필터">
    <div class="flex min-w-48 flex-col gap-1">
      <label :for="roomSelectId" class="text-gray700-label">방</label>
      <select :id="roomSelectId" v-model="roomKey" class="input-white-base">
        <option :value="ALL">전체 방</option>
        <option v-for="room in roomOptions" :key="room.roomKey" :value="room.roomKey">
          {{ room.roomName }} ({{ room.summary.itemCount }})
        </option>
      </select>
    </div>
    <UiSegmentedControl v-model="kind" label="종류" :options="kindOptions" />
    <UiButton v-if="isFiltered(filter)" size="sm" variant="ghost" @click="filter = { roomKey: ALL, kind: ALL }">
      필터 초기화
    </UiButton>
  </div>
</template>
