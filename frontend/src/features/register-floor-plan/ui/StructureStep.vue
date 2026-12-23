<script setup lang="ts">
import { RefreshCcw, Trash2 } from '@lucide/vue'
import {
  UiAlert,
  UiBadge,
  UiButton,
  UiSegmentedControl,
  UiSelect,
  UiTextField,
  UiTooltip,
} from '@naisa/ui'
import { computed, ref, shallowRef } from 'vue'

import {
  DOOR_TYPE_LABELS,
  DOOR_TYPES,
  doorSymbol,
  type DoorType,
  doorTypeOf,
  isOpenBetween,
  nextDoorDirection,
  type Opening,
  openStrips,
  type Room,
  sharedEdge,
  WALL_THICKNESS,
  type WallSide,
} from '@/entities/workspace'

import {
  createOpening,
  createRoom,
  findWall,
  moveRoom,
  type Point,
  removeRoomFrom,
  resizeRoom,
  setOpenBetween,
  type WallPoint,
} from '../lib/structure'
import PlanCanvas from './PlanCanvas.vue'

type Tool = 'room' | 'door' | 'window' | 'move'

/** 평면도 위에 방·문·창을 그리고 치수를 고친다. 방 좌표는 mm, 캔버스 좌표는 이미지 px이다. */
const { scale, errors } = defineProps<{
  url?: string
  width: number
  height: number
  /** 이미지 1px이 나타내는 mm */
  scale: number
  errors: Map<string, string[]>
}>()
const rooms = defineModel<Room[]>('rooms', { required: true })

const tool = ref<Tool>(rooms.value.length ? 'move' : 'room')
const selectedId = ref(rooms.value[0]?.id)
const notice = ref('')
const draft = shallowRef<Room>()

const tools: { value: Tool; label: string }[] = [
  { value: 'room', label: '방' },
  { value: 'door', label: '문' },
  { value: 'window', label: '창' },
  { value: 'move', label: '선택·이동' },
]
const guides: Record<Tool, string> = {
  room: '방 안쪽 벽을 따라 모서리에서 반대쪽 모서리까지 끌어 주세요.',
  door: '문이 있는 벽을 누르거나, 문 폭만큼 벽을 따라 끌어 주세요.',
  window: '창이 있는 벽을 누르거나, 창 폭만큼 벽을 따라 끌어 주세요.',
  move: '방을 누르면 선택되고, 끌면 옮겨져요.',
}
const wallNames: Record<WallSide, string> = {
  north: '위쪽 벽',
  south: '아래쪽 벽',
  west: '왼쪽 벽',
  east: '오른쪽 벽',
}
const sizes = [
  { key: 'width', label: '가로(mm)' },
  { key: 'depth', label: '깊이(mm)' },
  { key: 'height', label: '높이(mm)' },
] as const

const selected = computed(() => rooms.value.find(({ id }) => id === selectedId.value))
const doorTypes = DOOR_TYPES.map((value) => ({ value, label: DOOR_TYPE_LABELS[value] }))
/** 고른 방과 맞닿은 방. 벽 없이 이을 수 있다. */
const touching = computed(() => {
  const room = selected.value
  if (!room) return []
  return rooms.value.filter((other) => other.id !== room.id && sharedEdge(room, other))
})
/** 이어진 두 방 사이 벽 자리. 방과 같은 색으로 칠해 한 공간으로 보이게 한다. */
const strips = computed(() =>
  openStrips(rooms.value).map((rect) => ({
    x: rect.left,
    y: rect.top,
    width: rect.right - rect.left,
    height: rect.bottom - rect.top,
  })),
)
const shapes = computed(() => (draft.value ? [...rooms.value, draft.value] : rooms.value))

const replace = (room: Room) =>
  (rooms.value = rooms.value.map((item) => (item.id === room.id ? room : item)))

const toPlan = ({ x, z }: Point): Point => ({ x: x * scale, z: z * scale })
let from: Point = { x: 0, z: 0 }
let to: Point = { x: 0, z: 0 }
let wall: WallPoint | undefined
let original: Room | undefined

function start(pixel: Point) {
  from = to = toPlan(pixel)
  notice.value = ''
  wall = undefined
  original = undefined
  if (tool.value === 'move') {
    original = rooms.value.find(
      ({ x, z, width, depth }) =>
        from.x >= x && from.x <= x + width && from.z >= z && from.z <= z + depth,
    )
    if (original) selectedId.value = original.id
  } else if (tool.value !== 'room') {
    wall = findWall(from, rooms.value, Math.max(300, WALL_THICKNESS * 2))
    if (wall) selectedId.value = wall.roomId
    else notice.value = '먼저 방을 그린 뒤, 그 방의 벽을 눌러 주세요.'
  }
}
/** 손떨림 정도의 움직임은 누른 것으로 본다. */
const dragged = () => Math.hypot(to.x - from.x, to.z - from.z) >= 150

function move(pixel: Point) {
  to = toPlan(pixel)
  if (tool.value === 'room') draft.value = dragged() ? createRoom(from, to, rooms.value) : undefined
  else if (original && dragged())
    replace(
      moveRoom(
        original,
        { x: original.x + to.x - from.x, z: original.z + to.z - from.z },
        rooms.value,
      ),
    )
}
function end(cancelled: boolean) {
  const room = draft.value
  draft.value = undefined
  if (cancelled) {
    if (original) replace(original)
    return
  }
  if (room) {
    rooms.value = [...rooms.value, room]
    selectedId.value = room.id
  } else if (wall) {
    addOpening(tool.value === 'door' ? 'door' : 'window', wall)
  }
}
function addOpening(type: Opening['type'], point: WallPoint) {
  const room = rooms.value.find(({ id }) => id === point.roomId)
  if (!room) return
  const opening = createOpening(type, room, point, dragged() ? to : undefined)
  const blocked = room.openings.some(
    ({ wall: side, offset, width }) =>
      side === opening.wall &&
      opening.offset < offset + width &&
      offset < opening.offset + opening.width,
  )
  if (blocked) notice.value = '이미 문이나 창이 있는 자리예요.'
  else replace({ ...room, openings: [...room.openings, opening] })
}

function setSize(room: Room, key: 'width' | 'depth' | 'height', value: unknown) {
  // 입력칸을 비우면 빈 문자열이 온다. 0으로 두면 오류로 안내된다.
  const size = Number(value)
  replace(key === 'height' ? { ...room, height: size } : resizeRoom(room, { [key]: size }))
}
const setOpeningWidth = (room: Room, index: number, value: unknown) =>
  replace({
    ...room,
    openings: room.openings.map((item, i) =>
      i === index ? { ...item, width: Number(value) } : item,
    ),
  })
const turnDoor = (room: Room, index: number) =>
  replace({
    ...room,
    openings: room.openings.map((item, i) =>
      i === index ? { ...item, ...nextDoorDirection(item) } : item,
    ),
  })
const setDoorType = (room: Room, index: number, doorType: DoorType) =>
  replace({
    ...room,
    openings: room.openings.map((item, i) => {
      if (i !== index) return item
      const next: Opening = { ...item, doorType }
      // 여닫이는 기본값이라 적지 않는다.
      if (doorType === 'swing') delete next.doorType
      return next
    }),
  })
/** 경첩 쪽은 벽을 방 안에서 바라본 왼쪽·오른쪽으로 말한다. */
function doorDirection(opening: Opening) {
  const { wall, hinge = 'start', swing = 'in' } = opening
  // 방 안에서 보면 위쪽·오른쪽 벽은 offset이 왼쪽에서, 아래쪽·왼쪽 벽은 오른쪽에서 시작한다.
  const startIsLeft = wall === 'north' || wall === 'east'
  const left = (hinge === 'start') === startIsLeft
  const inward = swing === 'in' ? '안쪽' : '바깥쪽'
  switch (doorTypeOf(opening)) {
    case 'sliding':
      return `${left ? '왼쪽' : '오른쪽'}으로 밀려 열림`
    case 'double':
      return `${inward}으로 양쪽이 열림`
    case 'open':
      return '문짝 없음'
    case 'folding':
      return `${inward}으로 접혀 열림 · ${left ? '왼쪽' : '오른쪽'}에 접힘`
    default:
      return `${inward}으로 열림 · 경첩 ${left ? '왼쪽' : '오른쪽'}`
  }
}
const toggleOpen = (room: Room, other: Room, open: boolean) =>
  (rooms.value = setOpenBetween(rooms.value, room.id, other.id, open))
const removeOpening = (room: Room, index: number) =>
  replace({ ...room, openings: room.openings.filter((_, i) => i !== index) })
function removeRoom(room: Room) {
  rooms.value = removeRoomFrom(rooms.value, room.id)
  selectedId.value = rooms.value[0]?.id
}

function openingLine(room: Room, { wall: side, offset, width }: Opening) {
  const right = room.x + room.width
  const bottom = room.z + room.depth
  if (side === 'north' || side === 'south') {
    const y = side === 'north' ? room.z : bottom
    return { x1: room.x + offset, x2: room.x + offset + width, y1: y, y2: y }
  }
  const x = side === 'west' ? room.x : right
  return { x1: x, x2: x, y1: room.z + offset, y2: room.z + offset + width }
}
</script>

<template>
  <div class="grid gap-4 lg:grid-cols-[minmax(0,1fr)_280px]">
    <div class="min-w-0">
      <div class="mb-3 flex flex-wrap items-center gap-3">
        <UiSegmentedControl v-model="tool" label="그리기 도구" :options="tools" />
        <p class="min-w-0 flex-1 text-gray700-psm">{{ guides[tool] }}</p>
      </div>
      <PlanCanvas
        v-slot="{ unit }"
        :url="url"
        :width="width"
        :height="height"
        label="방과 문, 창을 그리는 평면도"
        @start="start"
        @move="move"
        @end="end"
      >
        <g :transform="`scale(${1 / scale})`">
          <rect
            v-for="(strip, index) in strips"
            :key="index"
            v-bind="strip"
            fill-opacity="0.35"
            class="fill-greenlily"
            data-open-boundary
          />
          <g v-for="room in shapes" :key="room.id">
            <rect
              :x="room.x"
              :y="room.z"
              :width="Math.max(room.width, 0)"
              :height="Math.max(room.depth, 0)"
              fill-opacity="0.35"
              :stroke-width="(room.id === selectedId ? 4 : 2) * unit * scale"
              :class="
                errors.has(room.id) ? 'fill-red45 stroke-red600' : 'fill-greenlily stroke-evergreen'
              "
            />
            <line
              v-for="(opening, index) in room.openings"
              :key="index"
              v-bind="openingLine(room, opening)"
              :stroke-width="8 * unit * scale"
              :class="opening.type === 'door' ? 'stroke-orange700' : 'stroke-blue700'"
            />
            <template v-for="(opening, index) in room.openings" :key="`swing-${index}`">
              <path
                v-if="opening.type === 'door'"
                :d="doorSymbol(room, opening).d"
                fill="none"
                class="stroke-orange700"
                :stroke-dasharray="doorSymbol(room, opening).solid ? undefined : '6 5'"
                :stroke-width="(doorSymbol(room, opening).solid ? 3 : 1.5) * unit * scale"
              />
            </template>
            <text
              :x="room.x + room.width / 2"
              :y="room.z + room.depth / 2"
              :font-size="13 * unit * scale"
              :stroke-width="4 * unit * scale"
              paint-order="stroke"
              text-anchor="middle"
              class="fill-black stroke-white font-bold tabular-nums"
            >
              {{ room.name }}
              <tspan :x="room.x + room.width / 2" dy="1.4em">
                {{ room.width.toLocaleString() }} × {{ room.depth.toLocaleString() }}
              </tspan>
            </text>
          </g>
        </g>
      </PlanCanvas>
      <p class="mt-2 flex gap-4 text-gray700-psm">
        <span class="flex items-center gap-1.5">
          <span class="h-1.5 w-5 bg-orange700" aria-hidden="true" />문
        </span>
        <span class="flex items-center gap-1.5">
          <span class="h-1.5 w-5 bg-blue700" aria-hidden="true" />창
        </span>
        <span class="flex items-center gap-1.5">
          <span class="h-3 w-5 bg-greenlily" aria-hidden="true" />벽 없이 이어진 곳
        </span>
      </p>
    </div>

    <div class="flex min-w-0 flex-col gap-4 lg:max-h-[62dvh] lg:overflow-y-auto lg:p-1">
      <UiAlert v-if="notice" variant="warning">{{ notice }}</UiAlert>
      <p v-if="!rooms.length" class="text-gray700-psm">
        아직 그린 방이 없어요. 방을 그리면 여기에서 이름과 치수를 고칠 수 있어요.
      </p>
      <ul v-else class="flex flex-wrap gap-2" aria-label="그린 방">
        <li v-for="room in rooms" :key="room.id">
          <UiButton
            size="sm"
            :variant="room.id === selectedId ? 'primary' : 'outline'"
            :aria-pressed="room.id === selectedId"
            @click="selectedId = room.id"
          >
            {{ room.name || '이름 없음' }}
            <UiBadge v-if="errors.has(room.id)" variant="danger">확인 필요</UiBadge>
          </UiButton>
        </li>
      </ul>

      <template v-if="selected">
        <UiAlert v-for="message in errors.get(selected.id)" :key="message" variant="danger">
          {{ message }}
        </UiAlert>
        <UiTextField
          :model-value="selected.name"
          label="방 이름"
          maxlength="20"
          @update:model-value="replace({ ...selected, name: String($event) })"
        />
        <div class="grid grid-cols-3 gap-2">
          <UiTextField
            v-for="size in sizes"
            :key="size.key"
            :model-value="selected[size.key] || ''"
            type="number"
            step="10"
            :label="size.label"
            @update:model-value="setSize(selected, size.key, $event)"
          />
        </div>
        <ul v-if="selected.openings.length" class="flex flex-col gap-2" aria-label="문과 창">
          <li
            v-for="(opening, index) in selected.openings"
            :key="index"
            class="flex flex-wrap items-end gap-2"
          >
            <label
              v-if="opening.type === 'door'"
              class="flex w-full flex-col gap-1 text-gray700-label"
            >
              문 종류 · {{ wallNames[opening.wall] }}
              <UiSelect
                :model-value="doorTypeOf(opening)"
                :options="doorTypes"
                @update:model-value="setDoorType(selected, index, $event)"
              />
            </label>
            <div class="min-w-0 flex-1">
              <UiTextField
                :model-value="opening.width || ''"
                type="number"
                step="10"
                :label="`${opening.type === 'door' ? '문' : '창'} · ${wallNames[opening.wall]} 폭(mm)`"
                @update:model-value="setOpeningWidth(selected, index, $event)"
              />
            </div>
            <UiTooltip
              v-if="opening.type === 'door' && doorTypeOf(opening) !== 'open'"
              :text="doorDirection(opening)"
              class="shrink-0"
            >
              <button
                type="button"
                :aria-label="`${wallNames[opening.wall]} 문 열리는 방향 바꾸기, 지금 ${doorDirection(opening)}`"
                class="flex size-11 items-center justify-center rounded-button text-gray500"
                @click="turnDoor(selected, index)"
              >
                <RefreshCcw class="size-4" aria-hidden="true" />
              </button>
            </UiTooltip>
            <button
              type="button"
              :aria-label="`${wallNames[opening.wall]} ${opening.type === 'door' ? '문' : '창'} 삭제`"
              class="flex size-11 shrink-0 items-center justify-center rounded-button text-gray500"
              @click="removeOpening(selected, index)"
            >
              <Trash2 class="size-4" aria-hidden="true" />
            </button>
          </li>
        </ul>
        <fieldset v-if="touching.length" class="flex flex-col gap-2">
          <legend class="mb-1 text-gray700-label">벽 없이 이어진 공간</legend>
          <p class="text-gray700-caption">
            ㄱ자·+자 거실처럼 한 공간을 사각형 여러 개로 나눠 그렸다면, 맞닿은 방을 골라 경계의 벽을
            없애요.
          </p>
          <label
            v-for="other in touching"
            :key="other.id"
            class="flex min-h-11 items-center gap-2 text-black-psm"
          >
            <input
              type="checkbox"
              class="size-4 accent-evergreen"
              :checked="isOpenBetween(selected, other)"
              @change="toggleOpen(selected, other, ($event.target as HTMLInputElement).checked)"
            />
            {{ other.name || '이름 없음' }}과(와) 벽 없이 이어짐
          </label>
        </fieldset>
        <UiButton size="sm" variant="dangerline" class="self-start" @click="removeRoom(selected)">
          이 방 지우기
        </UiButton>
      </template>
    </div>
  </div>
</template>
