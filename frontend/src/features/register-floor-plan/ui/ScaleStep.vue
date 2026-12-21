<script setup lang="ts">
import { UiTextField } from '@naisa/ui'

import type { PlanImage } from '../lib/imageFile'
import { LENGTH_RANGE, type Line, lineLength, type Point, straighten } from '../lib/structure'
import PlanCanvas from './PlanCanvas.vue'

/** 길이를 아는 벽에 선을 긋고 실제 길이를 입력해 축척을 맞춘다. */
const { image } = defineProps<{ image: PlanImage; lineError?: string; lengthError?: string }>()
const line = defineModel<Line>('line')
const length = defineModel<number | ''>('length', { required: true })

let before: Line | undefined
let anchor: Point = { x: 0, z: 0 }

function start(point: Point) {
  before = line.value
  anchor = point
  // 선 끝을 잡으면 반대쪽 끝을 두고 길이만 고친다.
  if (before) {
    const reach = Math.max(image.width, image.height) * 0.02
    const near = (end: Point) => Math.hypot(end.x - point.x, end.z - point.z) < reach
    if (near(before.to)) anchor = before.from
    else if (near(before.from)) anchor = before.to
  }
}
const move = (point: Point) => (line.value = { from: anchor, to: straighten(anchor, point) })
function end(cancelled: boolean) {
  if (cancelled || (line.value && lineLength(line.value) < 10)) line.value = before
}
</script>

<template>
  <div class="grid gap-4 lg:grid-cols-[minmax(0,1fr)_280px]">
    <PlanCanvas
      v-slot="{ unit }"
      :url="image.url"
      :width="image.width"
      :height="image.height"
      label="기준 길이를 표시하는 평면도"
      @start="start"
      @move="move"
      @end="end"
    >
      <g v-if="line" class="stroke-evergreen">
        <line
          :x1="line.from.x"
          :y1="line.from.z"
          :x2="line.to.x"
          :y2="line.to.z"
          :stroke-width="3 * unit"
        />
        <circle
          v-for="(point, index) in [line.from, line.to]"
          :key="index"
          :cx="point.x"
          :cy="point.z"
          :r="6 * unit"
          :stroke-width="2 * unit"
          class="fill-white"
        />
      </g>
    </PlanCanvas>
    <div class="flex flex-col gap-4">
      <p class="text-gray700-psm">
        평면도에 길이가 적힌 벽을 따라 선을 그어 주세요. 긴 벽일수록 치수가 정확해져요.
      </p>
      <p v-if="lineError" role="alert" class="text-xs text-red600-error">{{ lineError }}</p>
      <UiTextField
        v-model="length"
        type="number"
        step="10"
        :min="LENGTH_RANGE.min"
        :max="LENGTH_RANGE.max"
        label="선의 실제 길이(mm)"
        :error="lengthError"
        placeholder="길이를 mm 단위로 입력해 주세요"
      />
    </div>
  </div>
</template>
