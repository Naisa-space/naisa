<script setup lang="ts">
import { UiButton, UiTextField } from '@naisa/ui'
import { computed, reactive, ref, useId } from 'vue'

import { openingImage, type Room, type WallSide } from '@/entities/workspace'

import type { RoomInput } from '../lib/rooms'

const { room } = defineProps<{ room?: Room }>()
const emit = defineEmits<{ submit: [input: RoomInput]; remove: [] }>()

const wallOf = (type: 'door' | 'window') =>
  room?.openings.find((opening) => opening.type === type)?.wall ?? ''
const form = reactive<RoomInput>(
  room
    ? {
        name: room.name,
        width: room.width,
        depth: room.depth,
        height: room.height,
        door: wallOf('door'),
        window: wallOf('window'),
      }
    : { name: '거실', width: 4000, depth: 3500, height: 2300, door: 'south', window: 'north' },
)
const submitted = ref(false)
const id = useId()

const sizes = [
  { key: 'width', label: '가로(mm)', min: 1000, max: 20000 },
  { key: 'depth', label: '깊이(mm)', min: 1000, max: 20000 },
  { key: 'height', label: '높이(mm)', min: 1800, max: 5000 },
] as const
const walls: { value: WallSide | ''; label: string }[] = [
  { value: 'north', label: '위쪽 벽' },
  { value: 'east', label: '오른쪽 벽' },
  { value: 'south', label: '아래쪽 벽' },
  { value: 'west', label: '왼쪽 벽' },
  { value: '', label: '없음' },
]

const errors = computed(() => {
  const result: Partial<Record<keyof RoomInput, string>> = {}
  if (!form.name.trim()) result.name = '방 이름을 입력해 주세요'
  for (const { key, min, max } of sizes) {
    const value = form[key]
    if (!Number.isFinite(value) || value < min || value > max)
      result[key] = `${min.toLocaleString()}~${max.toLocaleString()}`
  }
  if (form.door && form.door === form.window) result.window = '문과 다른 벽을 골라 주세요'
  return result
})
const shown = computed(() => (submitted.value ? errors.value : {}))

function submit() {
  submitted.value = true
  if (!Object.keys(errors.value).length) emit('submit', { ...form })
}
</script>

<template>
  <form class="flex flex-col gap-4" novalidate @submit.prevent="submit">
    <UiTextField v-model="form.name" label="방 이름" maxlength="20" :error="shown.name" />
    <div class="grid grid-cols-3 gap-2">
      <UiTextField
        v-for="size in sizes"
        :key="size.key"
        v-model="form[size.key]"
        type="number"
        step="10"
        :label="size.label"
        :error="shown[size.key]"
      />
    </div>
    <div class="grid grid-cols-2 gap-2">
      <div v-for="type in ['door', 'window'] as const" :key="type" class="flex flex-col gap-1">
        <label :for="`${id}-${type}`" class="flex items-center gap-1 text-gray700-label">
          <img :src="openingImage(type)" alt="" class="size-8 object-contain" />
          {{ type === 'door' ? '문 위치' : '창 위치' }}
        </label>
        <select
          :id="`${id}-${type}`"
          v-model="form[type]"
          class="input-white-base"
          :aria-invalid="!!shown[type]"
        >
          <option v-for="wall in walls" :key="wall.value" :value="wall.value">
            {{ wall.label }}
          </option>
        </select>
        <p v-if="shown[type]" class="text-xs text-red600-error">{{ shown[type] }}</p>
      </div>
    </div>
    <div class="flex justify-end gap-2">
      <UiButton v-if="room" variant="dangerline" @click="emit('remove')">방 삭제</UiButton>
      <UiButton type="submit" class="flex-1">{{ room ? '방 수정하기' : '방 만들기' }}</UiButton>
    </div>
  </form>
</template>
