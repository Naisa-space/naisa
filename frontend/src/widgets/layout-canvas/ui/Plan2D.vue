<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, useTemplateRef } from 'vue'

import {
  doorSymbol,
  footprint,
  formatNumber,
  type Furniture,
  type FurnitureStatus,
  type Opening,
  openStrips,
  outletPoint,
  planBounds,
  type Room,
  WALL_THICKNESS,
} from '@/entities/workspace'
import { useLayoutEditorStore } from '@/features/edit-layout'

import { keepInPlace } from '../lib/keepInPlace'

const editor = useLayoutEditorStore()
const svg = useTemplateRef<SVGSVGElement>('svg')
/** 콘센트 표시 크기(mm). 벽 안쪽에 붙여 그린다. */
const OUTLET = 160
const outlets = computed(() =>
  editor.rooms.flatMap((room) =>
    (room.outlets ?? []).map((outlet, index) => {
      const { x, z } = outletPoint(room, outlet)
      const inward = { north: [0, 1], south: [0, -1], west: [1, 0], east: [-1, 0] }[outlet.wall]
      return {
        key: `${room.id}-${index}`,
        x: x + (inward[0]! * OUTLET) / 2,
        z: z + (inward[1]! * OUTLET) / 2,
      }
    }),
  ),
)
/** 동선 보기를 켰을 때 그리는 선분. 좁은 구간은 다른 색으로 그린다. */
const livingSegments = computed(() =>
  editor.showLiving
    ? editor.living.paths.flatMap(({ roomId, points, narrow }) =>
        points.slice(1).map((point, index) => ({
          key: `${roomId}-${index}`,
          x1: points[index]!.x,
          y1: points[index]!.z,
          x2: point.x,
          y2: point.z,
          narrow: narrow[index] ?? false,
        })),
      )
    : [],
)
/** 벽 없이 이어진 방 사이의 원래 벽 자리. 바닥색으로 덮어 한 공간으로 보이게 한다. */
const strips = computed(() =>
  openStrips(editor.rooms).map((rect) => ({
    x: rect.left,
    y: rect.top,
    width: rect.right - rect.left,
    height: rect.bottom - rect.top,
  })),
)
const blockedRooms = computed(() =>
  editor.showLiving
    ? editor.rooms.filter((room) =>
        editor.living.rooms.get(room.id)?.some(({ type }) => type === 'blocked'),
      )
    : [],
)
/** mm 좌표의 화면 중심과 1px이 나타내는 mm */
const view = reactive({ x: 0, z: 0, scale: 10, width: 0, height: 0 })
let fitted = false
let observer: ResizeObserver | undefined
/** 지난번 캔버스 중심의 화면 좌표(px). 크기가 바뀔 때 평면도를 제자리에 두는 데 쓴다. */
let lastCenter: { x: number; y: number } | undefined

const statusFill: Record<FurnitureStatus, string> = {
  OWNED: 'fill-darkivy-owned',
  PLANNED: 'fill-beechnut-planned',
  DISPOSAL: 'fill-tea-disposal',
}

const transform = computed(
  () =>
    `translate(${view.width / 2} ${view.height / 2}) scale(${1 / view.scale}) translate(${-view.x} ${-view.z})`,
)

function fit(room?: Room) {
  const target = room ? [room] : editor.rooms
  if (!target.length || !view.width) return
  const bounds = planBounds(target)
  view.x = (bounds.left + bounds.right) / 2
  view.z = (bounds.top + bounds.bottom) / 2
  view.scale = Math.max(
    (bounds.right - bounds.left) / Math.max(view.width - 160, 100),
    (bounds.bottom - bounds.top) / Math.max(view.height - 200, 100),
  )
  fitted = true
}
const zoom = (factor: number) => {
  view.scale = Math.min(80, Math.max(1, view.scale / factor))
}

onMounted(() => {
  observer = new ResizeObserver(([entry]) => {
    if (!entry?.contentRect.width) return
    view.width = entry.contentRect.width
    view.height = entry.contentRect.height
    const rect = svg.value!.getBoundingClientRect()
    const center = { x: rect.left + rect.width / 2, y: rect.top + rect.height / 2 }
    if (!fitted) fit()
    // 패널을 접거나 목록 줄이 바뀌어 크기가 달라져도 평면도는 화면에서 같은 자리에 둔다.
    else if (lastCenter) keepInPlace(view, lastCenter, center)
    lastCenter = center
  })
  observer.observe(svg.value!)
})
onBeforeUnmount(() => observer?.disconnect())

function toPlan(event: MouseEvent) {
  const rect = svg.value!.getBoundingClientRect()
  return {
    x: (event.clientX - rect.left - view.width / 2) * view.scale + view.x,
    z: (event.clientY - rect.top - view.height / 2) * view.scale + view.z,
  }
}

function onWheel(event: WheelEvent) {
  const before = toPlan(event)
  zoom(event.deltaY < 0 ? 1.12 : 1 / 1.12)
  const after = toPlan(event)
  view.x += before.x - after.x
  view.z += before.z - after.z
}

let gesture:
  | { type: 'pan'; x: number; z: number; moved: boolean }
  | { type: 'drag'; id: string; dx: number; dz: number; moved: boolean }
  | undefined
let pressed = { x: 0, y: 0 }
/** 가구를 끄는 중이면 벽·가구에 맞춘 기준선을 보여 준다. */
const dragging = ref(false)
const guides = computed(() =>
  dragging.value
    ? editor.snapGuides.map(({ axis, at, from, to, target }) => ({
        key: `${axis}-${at}`,
        target,
        ...(axis === 'x'
          ? { x1: at, x2: at, y1: from, y2: to }
          : { x1: from, x2: to, y1: at, y2: at }),
      }))
    : [],
)

function onPointerDown(event: PointerEvent, item?: Furniture) {
  if (event.button !== 0) return
  svg.value!.setPointerCapture(event.pointerId)
  pressed = { x: event.clientX, y: event.clientY }
  const point = toPlan(event)
  if (item) {
    editor.select(item.id)
    gesture = {
      type: 'drag',
      id: item.id,
      dx: item.x - point.x,
      dz: item.z - point.z,
      moved: false,
    }
  } else {
    gesture = { type: 'pan', ...point, moved: false }
  }
}
function onPointerMove(event: PointerEvent) {
  if (!gesture) return
  if (!gesture.moved) {
    if (Math.hypot(event.clientX - pressed.x, event.clientY - pressed.y) < 4) return
    gesture.moved = true
    if (gesture.type === 'drag') {
      editor.checkpoint()
      dragging.value = true
    }
  }
  const point = toPlan(event)
  if (gesture.type === 'drag') {
    editor.dragFurniture(gesture.id, point.x + gesture.dx, point.z + gesture.dz)
  } else {
    view.x += gesture.x - point.x
    view.z += gesture.z - point.z
  }
}
function onPointerUp() {
  if (gesture?.type === 'pan' && !gesture.moved) editor.select(undefined)
  if (dragging.value) editor.endDrag()
  dragging.value = false
  gesture = undefined
}

/** 벽 위 문·창의 시작점과 방향(도면 좌표) */
function openingLine(room: Room, { wall, offset, width }: Opening) {
  const horizontal = wall === 'north' || wall === 'south'
  const x = horizontal ? room.x + offset : wall === 'west' ? room.x : room.x + room.width
  const z = horizontal ? (wall === 'north' ? room.z : room.z + room.depth) : room.z + offset
  return { x1: x, z1: z, x2: horizontal ? x + width : x, z2: horizontal ? z : z + width }
}
/** 벽 두께의 가운데로 옮긴 선 */
function wallLine(room: Room, opening: Opening) {
  const line = openingLine(room, opening)
  const half = WALL_THICKNESS / 2
  const dx = opening.wall === 'west' ? -half : opening.wall === 'east' ? half : 0
  const dz = opening.wall === 'north' ? -half : opening.wall === 'south' ? half : 0
  return { x1: line.x1 + dx, y1: line.z1 + dz, x2: line.x2 + dx, y2: line.z2 + dz }
}

const drawPieces = () =>
  // 러그가 다른 가구를 가리지 않도록 낮은 것부터 그린다.
  [...editor.furniture]
    .sort((a, b) => a.height - b.height)
    .map((item) => {
      const rect = footprint(item)
      return {
        item,
        rect: {
          x: rect.left,
          y: rect.top,
          width: rect.right - rect.left,
          height: rect.bottom - rect.top,
        },
        // 겹침과 문 열리는 자리 모두 놓을 수 없는 자리로 보여 준다.
        collided: !!editor.issues.get(item.id)?.length,
        selected: item.id === editor.selectedId,
      }
    })

/** 3D로 보는 동안에는 숨어 있으므로 다시 계산하지 않는다. 2D로 돌아오면 그때 맞춘다. */
let shownPieces: ReturnType<typeof drawPieces> = []
const pieces = computed(() => {
  if (editor.mode !== '2d') return shownPieces
  shownPieces = drawPieces()
  return shownPieces
})

defineExpose({ fit, zoom })
</script>

<template>
  <svg
    ref="svg"
    class="size-full touch-none select-none"
    role="group"
    aria-label="2D 평면도"
    @pointerdown="onPointerDown($event)"
    @pointermove="onPointerMove"
    @pointerup="onPointerUp"
    @pointercancel="onPointerUp"
    @wheel.prevent="onWheel"
  >
    <defs>
      <pattern
        id="plan-grid"
        width="500"
        height="500"
        patternUnits="userSpaceOnUse"
        :patternTransform="transform"
      >
        <path d="M 500 0 H 0 V 500" fill="none" class="stroke-gray200" :stroke-width="view.scale" />
      </pattern>
    </defs>
    <rect width="100%" height="100%" fill="url(#plan-grid)" />

    <g :transform="transform">
      <g v-for="room in editor.rooms" :key="room.id">
        <rect
          class="fill-black-wall"
          :x="room.x - WALL_THICKNESS"
          :y="room.z - WALL_THICKNESS"
          :width="room.width + WALL_THICKNESS * 2"
          :height="room.depth + WALL_THICKNESS * 2"
        />
      </g>
      <rect
        v-for="(strip, index) in strips"
        :key="index"
        v-bind="strip"
        class="fill-aloewash-floor"
        data-open-boundary
      />
      <g v-for="room in editor.rooms" :key="room.id">
        <rect
          :class="editor.focusedRoomId === room.id ? 'fill-greenlily-room' : 'fill-aloewash-floor'"
          :x="room.x"
          :y="room.z"
          :width="room.width"
          :height="room.depth"
        />
        <template v-for="(opening, index) in room.openings" :key="index">
          <line
            v-bind="wallLine(room, opening)"
            class="stroke-white"
            :stroke-width="opening.type === 'door' ? WALL_THICKNESS + 2 : WALL_THICKNESS * 0.6"
          />
          <path
            v-if="opening.type === 'door'"
            :d="doorSymbol(room, opening).d"
            fill="none"
            :class="doorSymbol(room, opening).solid ? 'stroke-gray700' : 'stroke-gray500'"
            :stroke-dasharray="doorSymbol(room, opening).solid ? undefined : '6 5'"
            :stroke-width="doorSymbol(room, opening).solid ? 3 : 1.5"
            vector-effect="non-scaling-stroke"
          />
        </template>
        <text
          :x="room.x + room.width / 2"
          :y="room.z - WALL_THICKNESS - 14 * view.scale"
          :font-size="13 * view.scale"
          text-anchor="middle"
          class="fill-gray700 font-semibold tabular-nums"
        >
          {{ room.name }} · {{ room.width.toLocaleString() }} × {{ room.depth.toLocaleString() }} mm
        </text>
      </g>

      <g
        v-for="{ item, rect, collided, selected } in pieces"
        :key="item.id"
        class="cursor-move"
        @pointerdown.stop="onPointerDown($event, item)"
      >
        <rect
          v-bind="rect"
          rx="40"
          class="stroke-white"
          :class="[statusFill[item.status], { 'opacity-60': item.kind === 'rug' }]"
          stroke-width="1.5"
          vector-effect="non-scaling-stroke"
        />
        <rect v-if="collided" v-bind="rect" rx="40" class="fill-red600 opacity-45" />
        <!-- 가구의 정면 -->
        <line
          :x1="-item.width / 2 + 80"
          :x2="item.width / 2 - 80"
          :y1="item.depth / 2 - 50"
          :y2="item.depth / 2 - 50"
          :transform="`translate(${item.x} ${item.z}) rotate(${item.rotation})`"
          class="stroke-white opacity-80"
          stroke-width="2"
          vector-effect="non-scaling-stroke"
        />
        <rect
          v-if="selected"
          :x="rect.x - 4 * view.scale"
          :y="rect.y - 4 * view.scale"
          :width="rect.width + 8 * view.scale"
          :height="rect.height + 8 * view.scale"
          :rx="40 + 4 * view.scale"
          fill="none"
          class="stroke-evergreen-selected"
          stroke-width="3"
          vector-effect="non-scaling-stroke"
        />
        <g
          :transform="`translate(${item.kind === 'rug' ? rect.x + rect.width - 16 * view.scale : item.x} ${item.kind === 'rug' ? rect.y + 16 * view.scale : item.z}) scale(${view.scale})`"
        >
          <circle
            r="12"
            stroke-width="2"
            :class="selected ? 'fill-evergreen stroke-white' : 'fill-white stroke-evergreen'"
          />
          <text
            y="4"
            font-size="12"
            text-anchor="middle"
            class="font-bold tabular-nums"
            :class="selected ? 'fill-white' : 'fill-evergreen'"
          >
            {{ formatNumber(item.number) }}
          </text>
        </g>
      </g>

      <g class="pointer-events-none">
        <rect
          v-for="outlet in outlets"
          :key="outlet.key"
          :x="outlet.x - OUTLET / 2"
          :y="outlet.z - OUTLET / 2"
          :width="OUTLET"
          :height="OUTLET"
          rx="30"
          class="fill-white stroke-gray700"
          stroke-width="1.5"
          vector-effect="non-scaling-stroke"
        >
          <title>콘센트</title>
        </rect>
        <rect
          v-for="room in blockedRooms"
          :key="room.id"
          :x="room.x"
          :y="room.z"
          :width="room.width"
          :height="room.depth"
          fill="none"
          class="stroke-red600"
          stroke-width="3"
          stroke-dasharray="10 6"
          vector-effect="non-scaling-stroke"
        />
        <line
          v-for="segment in livingSegments"
          :key="segment.key"
          :x1="segment.x1"
          :y1="segment.y1"
          :x2="segment.x2"
          :y2="segment.y2"
          :class="segment.narrow ? 'stroke-orange700' : 'stroke-evergreen'"
          stroke-width="4"
          stroke-linecap="round"
          stroke-dasharray="1 9"
          vector-effect="non-scaling-stroke"
        />
        <!-- 끄는 가구가 벽·다른 가구에 딱 맞으면 그 기준선을 보여 준다. -->
        <line
          v-for="guide in guides"
          :key="guide.key"
          :x1="guide.x1"
          :y1="guide.y1"
          :x2="guide.x2"
          :y2="guide.y2"
          :data-snap="guide.target"
          class="stroke-evergreen"
          stroke-width="2"
          stroke-dasharray="6 4"
          vector-effect="non-scaling-stroke"
        />
      </g>
    </g>
  </svg>
</template>
