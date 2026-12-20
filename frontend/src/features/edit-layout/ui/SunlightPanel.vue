<script setup lang="ts">
import { Pause, Play, X } from '@lucide/vue'
import { UiButton } from '@naisa/ui'
import { computed, onBeforeUnmount, ref, watch } from 'vue'

import { REGIONS } from '@/entities/workspace'

import { useLayoutEditorStore } from '../model/layoutEditorStore'

/** 시간 막대의 범위(분). 해가 떠 있는 시간을 넉넉히 덮는다. */
const START = 5 * 60
const END = 20 * 60
/** 재생할 때 한 번에 넘기는 시간(분)과 간격(ms). 15시간을 약 12초에 본다. */
const PLAY_STEP = 10
const PLAY_INTERVAL = 130

const editor = useLayoutEditorStore()
const state = computed(() => editor.sunlight!)
const sun = computed(() => editor.sun!)
const north = computed(() => editor.page?.north ?? 0)
const playing = ref(false)
let timer: ReturnType<typeof setInterval> | undefined

const clock = (minutes: number) =>
  `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(Math.round(minutes % 60)).padStart(2, '0')}`
const DIRECTIONS = ['북', '북동', '동', '남동', '남', '남서', '서', '북서']
const compass = (degrees: number) => DIRECTIONS[Math.round(degrees / 45) % 8]

const readout = computed(() => {
  const { altitude, azimuth, times } = sun.value
  const light =
    altitude <= 0
      ? '해가 졌어요'
      : `해가 ${compass(azimuth)}쪽 ${Math.round(altitude)}° 높이에 있어요`
  const day = times ? `일출 ${clock(times.sunrise)} · 일몰 ${clock(times.sunset)}` : ''
  return { light, day }
})

function stop() {
  playing.value = false
  clearInterval(timer)
}
function togglePlay() {
  if (playing.value) return stop()
  if (state.value.minutes >= END) editor.setSunlight({ minutes: START })
  playing.value = true
  timer = setInterval(() => {
    const next = state.value.minutes + PLAY_STEP
    editor.setSunlight({ minutes: Math.min(next, END) })
    if (next >= END) stop()
  }, PLAY_INTERVAL)
}
watch(
  () => editor.sunlight,
  (value) => !value && stop(),
)
onBeforeUnmount(stop)
</script>

<template>
  <section
    class="pointer-events-auto w-72 space-y-3 rounded-card border border-gray200 bg-white p-4 text-sm shadow-card"
    aria-label="채광 보기"
  >
    <div class="flex items-center justify-between">
      <h2 class="font-semibold">채광 보기</h2>
      <button
        type="button"
        aria-label="채광 보기 닫기"
        class="flex size-7 items-center justify-center rounded-full text-gray600 hover:bg-gray100"
        @click="editor.toggleSunlight"
      >
        <X class="size-4" aria-hidden="true" />
      </button>
    </div>

    <p aria-live="polite">
      <span class="font-semibold">{{ readout.light }}</span>
      <span v-if="readout.day" class="block text-xs text-gray600">{{ readout.day }}</span>
    </p>

    <div class="flex gap-2">
      <label class="flex-1">
        <span class="sr-only">날짜</span>
        <input
          type="date"
          class="input-white-base w-full"
          :value="state.day"
          @change="
            (event) => {
              const day = (event.target as HTMLInputElement).value
              if (day) editor.setSunlight({ day })
            }
          "
        />
      </label>
      <label>
        <span class="sr-only">지역</span>
        <select
          class="input-white-base w-24"
          :value="state.regionId"
          @change="editor.setSunlight({ regionId: ($event.target as HTMLSelectElement).value })"
        >
          <option v-for="region in REGIONS" :key="region.id" :value="region.id">
            {{ region.name }}
          </option>
        </select>
      </label>
    </div>

    <div class="flex items-center gap-2">
      <UiButton
        size="sm"
        variant="outline"
        :aria-label="playing ? '하루 흐름 멈추기' : '하루 흐름 재생'"
        @click="togglePlay"
      >
        <component :is="playing ? Pause : Play" class="size-4" aria-hidden="true" />
      </UiButton>
      <label class="flex flex-1 items-center gap-2">
        <span class="sr-only">시각</span>
        <input
          type="range"
          class="flex-1 accent-evergreen"
          :min="START"
          :max="END"
          step="10"
          :value="state.minutes"
          :aria-valuetext="clock(state.minutes)"
          @input="
            editor.setSunlight({ minutes: Number(($event.target as HTMLInputElement).value) })
          "
        />
      </label>
      <output class="w-11 text-right tabular-nums">{{ clock(state.minutes) }}</output>
    </div>

    <label class="flex items-center gap-2">
      <span class="w-14 shrink-0">북쪽</span>
      <input
        type="range"
        class="flex-1 accent-evergreen"
        min="0"
        max="345"
        step="15"
        :value="north"
        :disabled="editor.readOnly"
        :aria-valuetext="`도면 위쪽에서 시계 방향 ${north}도`"
        @change="editor.setNorth(Number(($event.target as HTMLInputElement).value))"
      />
      <span
        class="flex size-7 items-center justify-center rounded-full border border-gray200 text-xs font-bold"
        :style="{ transform: `rotate(${north}deg)` }"
        aria-hidden="true"
        >N</span
      >
    </label>
    <p class="text-xs text-gray600">
      도면 위쪽이 실제로 어느 쪽인지 맞춰 주세요. 같이 보는 사람 모두에게 저장돼요.
    </p>
  </section>
</template>
