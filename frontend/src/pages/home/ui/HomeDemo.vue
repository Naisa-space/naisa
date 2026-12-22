<script setup lang="ts">
import { GripVertical, Maximize, Minus, Plus, RotateCw, RotateCcw } from '@lucide/vue'
import { computed, defineAsyncComponent, onBeforeUnmount, ref, useTemplateRef } from 'vue'

import {
  createSamplePlan,
  doorSwingPath,
  FURNITURE_CATALOG,
  findPlacementIssues,
  footprint,
  formatNumber,
  formatSize,
  furnitureImage,
  planBounds,
  WALL_THICKNESS,
  type Furniture,
  type FurnitureKind,
  type Opening,
  type Room,
  type Rotation,
} from '@/entities/workspace'

/**
 * 메인에서 바로 해 보는 배치 체험. 서버·저장 없이 이 컴포넌트 안에서만 움직인다.
 * 도면의 가구를 오른쪽으로 끌면 카드가 되고, 카드를 도면으로 끌면 그 자리에 놓인다.
 * 겹침·문 막힘은 실제 편집기와 같은 findPlacementIssues로 판정한다.
 */
/** 3D는 눌렀을 때만 불러온다(Three.js가 커서 메인 첫 화면을 느리게 하지 않게). */
const LayoutViewer3D = defineAsyncComponent(() =>
  import('@/widgets/layout-canvas').then(({ LayoutViewer3D }) => LayoutViewer3D),
)
const mode = ref<'2d' | '3d'>('2d')
const viewer3d = ref<{ zoom: (factor: number) => void; fit: () => void }>()
/** 2D 확대 배율. 도면 가운데를 기준으로 viewBox를 줄인다. */
const zoom2d = ref(1)
const ZOOM_MIN = 0.6
const ZOOM_MAX = 3
function zoom(factor: number) {
  if (mode.value === '3d') return viewer3d.value?.zoom(factor)
  zoom2d.value = Math.min(ZOOM_MAX, Math.max(ZOOM_MIN, zoom2d.value * factor))
}
function fit() {
  if (mode.value === '3d') return viewer3d.value?.fit()
  zoom2d.value = 1
  pan.value = { x: 0, z: 0 }
}
/** 2D 빈 곳을 끌면 도면이 움직인다(확대한 뒤 다른 곳을 볼 때). */
const pan = ref({ x: 0, z: 0 })
let panning: { x: number; y: number; start: { x: number; z: number }; scale: number } | undefined
function startPan(event: PointerEvent) {
  if (event.target !== event.currentTarget && !(event.target as Element).closest('.room-floor')) return
  const matrix = svg.value?.getScreenCTM()
  panning = { x: event.clientX, y: event.clientY, start: { ...pan.value }, scale: matrix ? 1 / matrix.a : 1 }
  window.addEventListener('pointermove', onPan)
  window.addEventListener('pointerup', endPan)
}
function onPan(event: PointerEvent) {
  if (!panning) return
  pan.value = {
    x: panning.start.x - (event.clientX - panning.x) * panning.scale,
    z: panning.start.z - (event.clientY - panning.y) * panning.scale,
  }
}
function endPan() {
  panning = undefined
  window.removeEventListener('pointermove', onPan)
  window.removeEventListener('pointerup', endPan)
}
const failed3d = ref(false)

const TRAY_KINDS: FurnitureKind[] = ['desk', 'chair', 'nightstand', 'drawer']
const PADDING = 500
const GRID = 10

const rooms = ref<Room[]>([])
const furniture = ref<Furniture[]>([])
const tray = ref<Furniture[]>([])
const selectedId = ref<string>()

function reset() {
  const sample = createSamplePlan()
  rooms.value = sample.rooms
  furniture.value = sample.furniture
  let number = sample.furniture.length
  tray.value = TRAY_KINDS.map((kind) => {
    const base = FURNITURE_CATALOG.find((item) => item.kind === kind)!
    return { ...base, id: crypto.randomUUID(), number: ++number, status: 'OWNED', x: 0, z: 0, rotation: 0 }
  })
  selectedId.value = undefined
}
reset()

const bounds = computed(() => planBounds(rooms.value))
const viewBox = computed(() => {
  const { left, top, right, bottom } = bounds.value
  const width = (right - left + PADDING * 2) / zoom2d.value
  const height = (bottom - top + PADDING * 2) / zoom2d.value
  const cx = (left + right) / 2 + pan.value.x
  const cz = (top + bottom) / 2 + pan.value.z
  return `${cx - width / 2} ${cz - height / 2} ${width} ${height}`
})
const issues = computed(() => findPlacementIssues({ rooms: rooms.value, furniture: furniture.value }))
const selected = computed(() => furniture.value.find(({ id }) => id === selectedId.value))
const pieces = computed(() =>
  [...furniture.value].sort((a, b) => a.height - b.height).map((item) => ({ item, rect: footprint(item) })),
)

function openingLine(room: Room, { wall, offset, width }: Opening) {
  const horizontal = wall === 'north' || wall === 'south'
  const x = horizontal ? room.x + offset : wall === 'west' ? room.x : room.x + room.width
  const z = horizontal ? (wall === 'north' ? room.z : room.z + room.depth) : room.z + offset
  const half = WALL_THICKNESS / 2
  const dx = wall === 'west' ? -half : wall === 'east' ? half : 0
  const dz = wall === 'north' ? -half : wall === 'south' ? half : 0
  return { x1: x + dx, y1: z + dz, x2: (horizontal ? x + width : x) + dx, y2: (horizontal ? z : z + width) + dz }
}

/* 끌기: 도면 안 이동, 도면 → 카드, 카드 → 도면을 포인터 하나로 다룬다(마우스·터치 공통). */
const svg = useTemplateRef<SVGSVGElement>('svg')
const planArea = useTemplateRef<HTMLElement>('planArea')
const trayEl = useTemplateRef<HTMLElement>('trayEl')
type Drag =
  | { from: 'plan'; id: string; dx: number; dz: number }
  | { from: 'tray'; id: string }
const drag = ref<Drag>()
const ghost = ref<{ x: number; y: number; item: Furniture }>()
const overTray = ref(false)
const overPlan = ref(false)

function toPlan(clientX: number, clientY: number) {
  const matrix = svg.value?.getScreenCTM()
  if (!matrix) return { x: 0, z: 0 }
  const point = new DOMPoint(clientX, clientY).matrixTransform(matrix.inverse())
  return { x: Math.round(point.x / GRID) * GRID, z: Math.round(point.y / GRID) * GRID }
}
const inside = (element: Element | null | undefined, x: number, y: number) => {
  const rect = element?.getBoundingClientRect()
  return !!rect && x >= rect.left && x <= rect.right && y >= rect.top && y <= rect.bottom
}

function startPlanDrag(event: PointerEvent, item: Furniture) {
  event.preventDefault()
  selectedId.value = item.id
  const point = toPlan(event.clientX, event.clientY)
  drag.value = { from: 'plan', id: item.id, dx: point.x - item.x, dz: point.z - item.z }
  listen()
}
function startTrayDrag(event: PointerEvent, item: Furniture) {
  event.preventDefault()
  drag.value = { from: 'tray', id: item.id }
  ghost.value = { x: event.clientX, y: event.clientY, item }
  listen()
}

function onMove(event: PointerEvent) {
  const current = drag.value
  if (!current) return
  overTray.value = current.from === 'plan' && inside(trayEl.value, event.clientX, event.clientY)
  overPlan.value = current.from === 'tray' && inside(planArea.value, event.clientX, event.clientY)
  if (current.from === 'tray') {
    ghost.value = { ...ghost.value!, x: event.clientX, y: event.clientY }
    return
  }
  const point = toPlan(event.clientX, event.clientY)
  furniture.value = furniture.value.map((item) =>
    item.id === current.id ? { ...item, x: point.x - current.dx, z: point.z - current.dz } : item,
  )
}

function onUp(event: PointerEvent) {
  const current = drag.value
  if (current?.from === 'plan' && overTray.value) toTray(current.id)
  if (current?.from === 'tray' && overPlan.value) {
    // 3D에서는 바닥 좌표를 알 수 없어 첫 방 가운데에 놓는다.
    toPlan2(current.id, mode.value === '2d' ? toPlan(event.clientX, event.clientY) : undefined)
  }
  drag.value = undefined
  ghost.value = undefined
  overTray.value = false
  overPlan.value = false
  unlisten()
}

function listen() {
  window.addEventListener('pointermove', onMove)
  window.addEventListener('pointerup', onUp)
}
function unlisten() {
  window.removeEventListener('pointermove', onMove)
  window.removeEventListener('pointerup', onUp)
}
onBeforeUnmount(() => {
  unlisten()
  endPan()
})

/** 도면의 가구를 오른쪽 카드로 뺀다. */
function toTray(id: string) {
  const item = furniture.value.find((entry) => entry.id === id)
  if (!item) return
  furniture.value = furniture.value.filter((entry) => entry.id !== id)
  tray.value = [item, ...tray.value]
  if (selectedId.value === id) selectedId.value = undefined
}
/** 카드를 도면의 그 자리(없으면 첫 방 가운데)에 놓는다. */
function toPlan2(id: string, point?: { x: number; z: number }) {
  const item = tray.value.find((entry) => entry.id === id)
  if (!item) return
  const room = rooms.value[0]!
  const at = point ?? { x: room.x + room.width / 2, z: room.z + room.depth / 2 }
  tray.value = tray.value.filter((entry) => entry.id !== id)
  furniture.value = [...furniture.value, { ...item, ...at }]
  selectedId.value = id
}
function rotate(step: 90 | -90) {
  const item = selected.value
  if (!item) return
  const rotation = (((item.rotation + step) % 360) + 360) % 360
  furniture.value = furniture.value.map((entry) =>
    entry.id === item.id ? { ...entry, rotation: rotation as Rotation } : entry,
  )
}

const collisionIds = computed(() => new Set(issues.value.keys()))
function move3d(id: string, x: number, z: number) {
  furniture.value = furniture.value.map((item) => (item.id === id ? { ...item, x, z } : item))
}

const fill = (item: Furniture) =>
  issues.value.has(item.id) ? '#f3c2bd' : item.status === 'PLANNED' ? '#c9b48f' : '#5c7d6c'
</script>

<template>
  <div class="demo">
    <div class="plan-box" :class="{ 'is-target': overPlan }">
      <div class="plan-top">
        <p class="plan-hint">
          {{
            mode === '2d'
              ? '가구를 끌어 옮기거나, 오른쪽으로 끌어 빼 보세요'
              : '빈 곳을 끌면 돌아가고, 가구를 끌면 옮겨져요'
          }}
        </p>
        <div class="mode" role="group" aria-label="보기 방식">
          <button type="button" :aria-pressed="mode === '2d'" @click="mode = '2d'">2D</button>
          <button type="button" :aria-pressed="mode === '3d'" @click="(mode = '3d'), (failed3d = false)">3D</button>
        </div>
      </div>
      <div ref="planArea" class="plan-area">
      <div class="zoom" role="group" aria-label="화면 크기">
        <button type="button" aria-label="확대" @click="zoom(1.25)"><Plus class="icon" aria-hidden="true" /></button>
        <button type="button" aria-label="축소" @click="zoom(0.8)"><Minus class="icon" aria-hidden="true" /></button>
        <button type="button" aria-label="전체 보기" @click="fit">
          <Maximize class="icon" aria-hidden="true" />
        </button>
      </div>
      <LayoutViewer3D
        ref="viewer3d"
        v-if="mode === '3d' && !failed3d"
        class="viewer3d"
        :rooms="rooms"
        :furniture="furniture"
        :selected-id="selectedId"
        :collision-ids="collisionIds"
        @select="(id) => (selectedId = id)"
        @drag="move3d"
        @failed="(failed3d = true), (mode = '2d')"
      />
      <svg
        v-else
        ref="svg"
        :viewBox="viewBox"
        role="img"
        aria-label="거실과 침실 예시 도면. 가구를 끌어 옮길 수 있다."
        class="plan"
        @pointerdown="startPan"
      >
        <g v-for="room in rooms" :key="room.id">
          <rect class="room-floor" :x="room.x" :y="room.z" :width="room.width" :height="room.depth" fill="#e8ecdf" />
          <rect
            :x="room.x - WALL_THICKNESS / 2"
            :y="room.z - WALL_THICKNESS / 2"
            :width="room.width + WALL_THICKNESS"
            :height="room.depth + WALL_THICKNESS"
            fill="none"
            stroke="#1f1f1f"
            :stroke-width="WALL_THICKNESS"
          />
          <template v-for="(opening, index) in room.openings" :key="index">
            <line
              v-bind="openingLine(room, opening)"
              :stroke="opening.type === 'window' ? '#ffffff' : '#e8ecdf'"
              :stroke-width="WALL_THICKNESS - 20"
            />
            <path
              v-if="opening.type === 'door'"
              :d="doorSwingPath(room, opening)"
              fill="none"
              stroke="#6b6b6b"
              stroke-width="20"
              stroke-dasharray="60 50"
            />
          </template>
          <text :x="room.x + room.width / 2" :y="room.z - 220" class="room-label">
            {{ room.name }} · {{ room.width.toLocaleString() }} × {{ room.depth.toLocaleString() }}
          </text>
        </g>
        <g
          v-for="{ item, rect } in pieces"
          :key="item.id"
          class="piece"
          :class="{ 'is-selected': item.id === selectedId, 'is-dragging': drag?.from === 'plan' && drag.id === item.id }"
          @pointerdown="startPlanDrag($event, item)"
        >
          <rect
            :x="rect.left"
            :y="rect.top"
            :width="rect.right - rect.left"
            :height="rect.bottom - rect.top"
            :fill="fill(item)"
            :stroke="issues.has(item.id) ? '#c0392b' : '#ffffff'"
            stroke-width="30"
            rx="40"
          />
          <circle :cx="item.x" :cy="item.z" r="150" fill="#ffffff" />
          <text :x="item.x" :y="item.z" class="piece-number">{{ formatNumber(item.number) }}</text>
        </g>
      </svg>
      </div>
      <p v-if="failed3d" class="plan-hint">이 기기에서는 3D를 표시하지 못해 2D로 보여 드려요.</p>
      <p class="plan-status" role="status">
        <template v-if="issues.size">겹치거나 문을 막는 가구가 {{ issues.size }}개예요.</template>
        <template v-else>겹치거나 문을 막는 가구가 없어요.</template>
      </p>
    </div>

    <aside ref="trayEl" class="side" :class="{ 'is-target': overTray }" aria-label="가구 카드">
      <div v-if="selected" class="selected">
        <img :src="furnitureImage(selected.kind)" alt="" />
        <div class="selected-info">
          <strong>{{ formatNumber(selected.number) }} · {{ selected.name }}</strong>
          <span>{{ formatSize(selected) }}</span>
          <span v-if="issues.get(selected.id)?.length" class="warn">{{ issues.get(selected.id)![0]!.message }}</span>
        </div>
        <div class="selected-actions">
          <button type="button" aria-label="왼쪽으로 돌리기" @click="rotate(-90)">
            <RotateCcw class="icon" aria-hidden="true" />
          </button>
          <button type="button" aria-label="오른쪽으로 돌리기" @click="rotate(90)">
            <RotateCw class="icon" aria-hidden="true" />
          </button>
          <button type="button" class="text" @click="toTray(selected.id)">빼기</button>
        </div>
      </div>

      <div class="tray-head">
        <strong>가구 카드</strong>
        <button type="button" class="text" @click="reset">처음 상태로</button>
      </div>
      <p class="tray-hint">카드를 왼쪽 도면으로 끌어 놓으면 그 자리에 배치돼요.</p>
      <ul class="tray">
        <li
          v-for="item in tray"
          :key="item.id"
          class="tray-card"
          :class="{ 'is-dragging': drag?.from === 'tray' && drag.id === item.id }"
          @pointerdown="startTrayDrag($event, item)"
        >
          <GripVertical class="grip" aria-hidden="true" />
          <img :src="furnitureImage(item.kind)" alt="" />
          <span class="tray-name">{{ item.name }}</span>
          <button type="button" class="place" @pointerdown.stop @click="toPlan2(item.id)">놓기</button>
        </li>
        <li v-if="!tray.length" class="tray-empty">도면의 가구를 여기로 끌어 오면 카드가 돼요.</li>
      </ul>
    </aside>

    <div v-if="ghost" class="ghost" :style="{ left: `${ghost.x}px`, top: `${ghost.y}px` }" aria-hidden="true">
      <img :src="furnitureImage(ghost.item.kind)" alt="" />
      {{ ghost.item.name }}
    </div>
  </div>
</template>

<style scoped>
.demo {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  gap: 16px;
  margin-top: 32px;
  user-select: none;
}
.plan-box,
.side {
  border-radius: 24px;
  background: #ffffff;
  padding: 20px;
  transition: box-shadow 0.2s ease;
}
.is-target {
  box-shadow: 0 0 0 3px var(--yellow, #ffd94d);
}
.plan-hint,
.tray-hint {
  font-size: 13px;
  color: var(--sub, #555);
}
.plan-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.mode {
  display: inline-flex;
  padding: 4px;
  border-radius: 12px;
  background: #f0f0f0;
}
.mode button {
  height: 32px;
  padding: 0 14px;
  border-radius: 9px;
  font-size: 13px;
  font-weight: 800;
  color: var(--sub, #555);
}
.mode button[aria-pressed='true'] {
  background: var(--deep, #173f34);
  color: #ffffff;
}
.plan-area {
  position: relative;
}
.zoom {
  position: absolute;
  right: 12px;
  bottom: 12px;
  z-index: 5;
  display: grid;
  gap: 4px;
  padding: 4px;
  border-radius: 12px;
  background: #ffffff;
  box-shadow: 0 4px 14px rgb(0 0 0 / 0.12);
}
.zoom button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 9px;
  color: var(--deep, #173f34);
}
.zoom button:hover {
  background: #f0f0f0;
}
.plan-area {
  overflow: hidden;
}
.viewer3d {
  height: 460px;
  margin-top: 8px;
  border-radius: 16px;
  background: #f4f4f2;
  touch-action: none;
}
.plan {
  cursor: move;
  display: block;
  width: 100%;
  height: auto;
  max-height: 460px;
  margin-top: 8px;
  touch-action: none;
}
.room-label {
  font-size: 200px;
  font-weight: 700;
  fill: #555c59;
  text-anchor: middle;
}
.piece {
  cursor: grab;
}
.piece.is-dragging {
  cursor: grabbing;
  opacity: 0.85;
}
.piece.is-selected rect {
  stroke: var(--deep, #173f34);
  stroke-width: 60;
}
.piece-number {
  font-size: 160px;
  font-weight: 800;
  fill: var(--deep, #173f34);
  text-anchor: middle;
  dominant-baseline: central;
  pointer-events: none;
}
.plan-status {
  margin-top: 8px;
  font-size: 14px;
  font-weight: 700;
  color: var(--deep, #173f34);
}

.side {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.selected {
  display: grid;
  grid-template-columns: 64px 1fr;
  gap: 10px;
  padding: 12px;
  border-radius: 16px;
  background: var(--green-soft, #e3efe9);
}
.selected img,
.tray-card img {
  width: 64px;
  height: 52px;
  object-fit: contain;
}
.selected-info {
  display: grid;
  gap: 2px;
  font-size: 13px;
}
.selected-info strong {
  font-size: 15px;
}
.warn {
  color: #c0392b;
  font-weight: 600;
}
.selected-actions {
  grid-column: 1 / -1;
  display: flex;
  gap: 6px;
}
.selected-actions button,
.place {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 32px;
  min-width: 32px;
  padding: 0 10px;
  border-radius: 10px;
  background: #ffffff;
  font-size: 13px;
  font-weight: 700;
  color: var(--deep, #173f34);
}
.selected-actions .text {
  margin-left: auto;
}
.icon {
  width: 16px;
  height: 16px;
}
.tray-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.tray-head .text {
  font-size: 13px;
  font-weight: 700;
  color: var(--green, #2f7a63);
}
.tray {
  display: grid;
  gap: 8px;
  overflow-y: auto;
  max-height: 360px;
}
.tray-card {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border: 1px solid #e5e5e5;
  border-radius: 14px;
  cursor: grab;
  touch-action: none;
  transition: transform 0.15s ease;
}
.tray-card:hover {
  transform: translateY(-2px);
}
.tray-card.is-dragging {
  opacity: 0.4;
}
.grip {
  width: 16px;
  height: 16px;
  color: #b5b5b5;
}
.tray-name {
  flex: 1;
  font-size: 14px;
  font-weight: 700;
}
.place {
  background: var(--green-soft, #e3efe9);
}
.tray-empty {
  padding: 16px;
  border: 1px dashed #d0d0d0;
  border-radius: 14px;
  font-size: 13px;
  color: var(--sub, #555);
  text-align: center;
}
.ghost {
  position: fixed;
  z-index: 50;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-radius: 14px;
  background: #ffffff;
  font-size: 14px;
  font-weight: 700;
  box-shadow: 0 12px 28px rgb(0 0 0 / 0.2);
  transform: translate(-50%, -50%) rotate(-3deg);
  pointer-events: none;
}
.ghost img {
  width: 40px;
  height: 32px;
  object-fit: contain;
}

@media (max-width: 820px) {
  .demo {
    grid-template-columns: 1fr;
  }
}
</style>
