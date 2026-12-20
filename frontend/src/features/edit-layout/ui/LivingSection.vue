<script setup lang="ts">
import { Plus, Trash2 } from '@lucide/vue'
import { UiAlert, UiButton } from '@naisa/ui'
import { computed, useId } from 'vue'

import {
  COMFORT_WIDTH,
  CORD_LENGTH,
  type LivingReport,
  type Outlet,
  PASS_WIDTH,
  type Room,
  type WallSide,
} from '@/entities/workspace'

/** 생활 동선 검사 결과와 콘센트 편집. 가구별 안내는 가구를 골랐을 때 따로 보여 준다. */
const { rooms, report, readOnly } = defineProps<{
  rooms: readonly Room[]
  report: LivingReport
  readOnly: boolean
}>()
const showPaths = defineModel<boolean>('showPaths', { required: true })
const emit = defineEmits<{ outlets: [roomId: string, outlets: Outlet[]] }>()
const id = useId()

const WALLS: { value: WallSide; label: string }[] = [
  { value: 'north', label: '북쪽 벽' },
  { value: 'east', label: '동쪽 벽' },
  { value: 'south', label: '남쪽 벽' },
  { value: 'west', label: '서쪽 벽' },
]
const wallLength = (room: Room, wall: WallSide) =>
  wall === 'north' || wall === 'south' ? room.width : room.depth

const roomIssues = computed(() =>
  rooms.flatMap((room) =>
    (report.rooms.get(room.id) ?? []).map((issue) => ({ room, ...issue })),
  ),
)
const hasDoors = computed(() => rooms.some((room) => room.openings.some(({ type }) => type === 'door')))

function add(room: Room) {
  const outlets = room.outlets ?? []
  emit('outlets', room.id, [...outlets, { wall: 'north', offset: Math.round(room.width / 2) }])
}
function change(room: Room, index: number, patch: Partial<Outlet>) {
  const outlets = (room.outlets ?? []).map((outlet, i) => (i === index ? { ...outlet, ...patch } : outlet))
  emit('outlets', room.id, outlets)
}
function remove(room: Room, index: number) {
  emit('outlets', room.id, (room.outlets ?? []).filter((_, i) => i !== index))
}
</script>

<template>
  <section aria-labelledby="living-title">
    <div class="flex items-center justify-between gap-2">
      <h3 id="living-title" class="text-black-h4">생활 동선</h3>
      <label class="flex items-center gap-2 text-gray700-psm">
        <input v-model="showPaths" type="checkbox" class="size-4 accent-evergreen" />
        도면에 길 보기
      </label>
    </div>
    <p class="mt-1 text-gray700-caption">
      문과 문 사이에 {{ PASS_WIDTH / 10 }}cm 길이 있는지, {{ COMFORT_WIDTH / 10 }}cm보다 좁은 곳이 있는지
      봐요. 콘센트를 넣으면 가전이 {{ CORD_LENGTH / 1000 }}m 안에 있는지도 봐요.
    </p>

    <p v-if="!hasDoors" class="mt-3 text-gray700-psm">문을 넣으면 지나갈 길을 살펴볼 수 있어요.</p>
    <p v-else-if="!roomIssues.length" class="mt-3 text-gray700-psm">모든 방에서 문과 문 사이로 지나갈 수 있어요.</p>
    <ul v-else class="mt-3 flex flex-col gap-2">
      <li v-for="(issue, index) in roomIssues" :key="index">
        <UiAlert :variant="issue.type === 'blocked' ? 'danger' : 'warning'">
          {{ issue.room.name }}: {{ issue.message }}
        </UiAlert>
      </li>
    </ul>

    <h4 class="mt-5 text-black-psm font-bold">콘센트</h4>
    <ul class="mt-2 flex flex-col gap-3">
      <li v-for="room in rooms" :key="room.id" class="rounded-input bg-gray100 p-3">
        <div class="flex items-center justify-between">
          <span class="text-gray900-psm font-semibold">{{ room.name }}</span>
          <UiButton size="sm" variant="ghost" :disabled="readOnly" @click="add(room)">
            <Plus class="size-4" aria-hidden="true" />추가
          </UiButton>
        </div>
        <p v-if="!room.outlets?.length" class="text-gray700-caption">아직 넣은 콘센트가 없어요.</p>
        <div
          v-for="(outlet, index) in room.outlets"
          :key="index"
          class="mt-2 grid grid-cols-[1fr_1fr_auto] items-end gap-2"
        >
          <label class="flex flex-col gap-1 text-gray700-label">
            벽
            <select
              :id="`${id}-${room.id}-${index}-wall`"
              :value="outlet.wall"
              class="input-white-base"
              :disabled="readOnly"
              @change="
                change(room, index, {
                  wall: ($event.target as HTMLSelectElement).value as WallSide,
                  offset: Math.min(outlet.offset, wallLength(room, ($event.target as HTMLSelectElement).value as WallSide)),
                })
              "
            >
              <option v-for="wall in WALLS" :key="wall.value" :value="wall.value">{{ wall.label }}</option>
            </select>
          </label>
          <label class="flex flex-col gap-1 text-gray700-label">
            벽 끝에서(mm)
            <input
              type="number"
              step="50"
              min="0"
              :max="wallLength(room, outlet.wall)"
              :value="outlet.offset"
              class="input-white-base"
              :disabled="readOnly"
              @change="change(room, index, { offset: Number(($event.target as HTMLInputElement).value) || 0 })"
            />
          </label>
          <UiButton
            size="sm"
            variant="ghost"
            :aria-label="`${room.name} 콘센트 ${index + 1} 삭제`"
            :disabled="readOnly"
            @click="remove(room, index)"
          >
            <Trash2 class="size-4" aria-hidden="true" />
          </UiButton>
        </div>
      </li>
    </ul>
  </section>
</template>
