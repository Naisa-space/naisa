<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import type { PublicPageGuide } from '@/entities/layout-share'

const props = defineProps<{ guide: PublicPageGuide }>()
const selectedRoomKey = ref('')

const roomKey = (room: PublicPageGuide['rooms'][number], index: number) =>
  room.roomId ?? `unassigned-${index}`

const selectedRoom = computed(() => {
  const index = props.guide.rooms.findIndex(
    (room, roomIndex) => roomKey(room, roomIndex) === selectedRoomKey.value,
  )
  return props.guide.rooms[index < 0 ? 0 : index]
})

watch(
  () => props.guide,
  (guide) => {
    selectedRoomKey.value = guide.rooms[0] ? roomKey(guide.rooms[0], 0) : ''
  },
  { immediate: true },
)

const millimeters = (value: number) => `${Math.round(value).toLocaleString('ko-KR')} mm`
const furnitureNumber = (value: number) => String(value).padStart(2, '0')
</script>

<template>
  <aside class="rounded-card border border-gray200 bg-white p-4 sm:p-5" aria-labelledby="guide-title">
    <div>
      <p class="text-xs font-semibold text-evergreen">모바일 현장 가이드</p>
      <h2 id="guide-title" class="mt-1 text-lg font-bold">방별 가구 위치</h2>
      <p class="mt-1 text-xs leading-5 text-gray700-sub">
        왼쪽 위를 기준으로 오른쪽(+X), 아래쪽(+Z) 거리이며 단위는 mm예요.
      </p>
    </div>

    <div
      v-if="guide.rooms.length"
      class="mt-4 flex gap-2 overflow-x-auto pb-2"
      role="tablist"
      aria-label="방 선택"
    >
      <button
        v-for="(room, index) in guide.rooms"
        :key="roomKey(room, index)"
        type="button"
        role="tab"
        :aria-selected="selectedRoomKey === roomKey(room, index)"
        class="shrink-0 rounded-full border px-3 py-2 text-sm font-semibold transition-colors"
        :class="
          selectedRoomKey === roomKey(room, index)
            ? 'border-evergreen bg-evergreen text-white'
            : 'border-gray200 bg-white text-gray700 hover:bg-gray100'
        "
        @click="selectedRoomKey = roomKey(room, index)"
      >
        {{ room.roomName }} · {{ room.furniture.length }}
      </button>
    </div>

    <div v-if="selectedRoom" class="mt-3 space-y-3" role="tabpanel">
      <article
        v-for="item in selectedRoom.furniture"
        :key="item.id"
        class="rounded-input border border-gray200 p-3"
      >
        <div class="flex items-start justify-between gap-3">
          <div class="flex min-w-0 items-center gap-2">
            <span class="rounded bg-gray100 px-2 py-1 text-xs font-bold text-gray700">
              {{ furnitureNumber(item.number) }}
            </span>
            <strong class="truncate">{{ item.name }}</strong>
          </div>
          <span class="shrink-0 text-xs font-semibold text-evergreen">{{ item.facing }}</span>
        </div>
        <dl class="mt-3 grid grid-cols-2 gap-x-3 gap-y-2 text-xs">
          <div>
            <dt class="text-gray700-sub">왼쪽 벽에서</dt>
            <dd class="mt-0.5 font-semibold">
              {{ item.offsetFromLeft === null ? '없음' : millimeters(item.offsetFromLeft) }}
            </dd>
          </div>
          <div>
            <dt class="text-gray700-sub">위쪽 벽에서</dt>
            <dd class="mt-0.5 font-semibold">
              {{ item.offsetFromTop === null ? '없음' : millimeters(item.offsetFromTop) }}
            </dd>
          </div>
          <div>
            <dt class="text-gray700-sub">전체 좌표</dt>
            <dd class="mt-0.5 font-semibold">X {{ millimeters(item.x) }} · Z {{ millimeters(item.z) }}</dd>
          </div>
          <div>
            <dt class="text-gray700-sub">시계 방향 회전</dt>
            <dd class="mt-0.5 font-semibold">{{ item.rotationDegrees }}°</dd>
          </div>
        </dl>
      </article>

      <p
        v-if="!selectedRoom.furniture.length"
        class="rounded-input bg-gray100 p-4 text-center text-sm text-gray700-sub"
      >
        이 방에 배치된 가구가 없어요.
      </p>
    </div>

    <p v-else class="mt-4 rounded-input bg-gray100 p-4 text-center text-sm text-gray700-sub">
      표시할 방별 배치 정보가 없어요.
    </p>
  </aside>
</template>
