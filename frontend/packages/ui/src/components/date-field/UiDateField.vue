<script setup lang="ts">
import { CalendarDays, ChevronLeft, ChevronRight } from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, ref, useAttrs, useId, watch } from 'vue'

/**
 * 브라우저 기본 달력 대신 쓰는 날짜 선택. 값은 input[type=date]와 같은 'YYYY-MM-DD' 문자열이고, 비우면 ''.
 * 누르면 버튼 아래에 앱 달력이 이어서 열린다. 방향키로 하루·한 주, PageUp/PageDown으로 한 달씩 움직인다.
 * id·class·disabled는 버튼에, 그 밖의 aria-*도 버튼에 붙는다.
 */
defineOptions({ inheritAttrs: false })
const {
  label,
  error,
  hint,
  min,
  max,
  placeholder = '날짜 선택',
  hideLabel = false,
} = defineProps<{
  label: string
  error?: string
  hint?: string
  min?: string
  max?: string
  placeholder?: string
  /** 라벨을 화면에서 숨기고 읽기 프로그램에만 알린다. */
  hideLabel?: boolean
}>()
const model = defineModel<string>({ default: '' })
const attrs = useAttrs()
const id = useId()
const buttonId = computed(() => (attrs.id as string | undefined) ?? `${id}-button`)
const gridId = `${id}-grid`
const WEEK = ['일', '월', '화', '수', '목', '금', '토']

const open = ref(false)
const above = ref(false)
const position = ref({ left: 0, top: 0, width: 0, wider: false })
/** 달력은 이보다 좁아지지 않는다. 버튼이 좁으면 달력이 오른쪽으로 더 나온다. */
const PANEL_MIN = 296
const trigger = ref<HTMLButtonElement>()
const panel = ref<HTMLDivElement>()
const host = ref<string | HTMLElement>('body')
/** 달력에서 키보드로 가리킨 날 */
const cursor = ref('')

const pad = (value: number) => String(value).padStart(2, '0')
const toKey = (date: Date) =>
  `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
const fromKey = (key: string) => {
  const [y, m, d] = key.split('-').map(Number)
  return new Date(y!, m! - 1, d!)
}
const valid = (key: string) => /^\d{4}-\d{2}-\d{2}$/.test(key)
const today = toKey(new Date())
const allowed = (key: string) => (!min || key >= min) && (!max || key <= max)
const disabled = computed(() => attrs.disabled !== undefined && attrs.disabled !== false)

const text = computed(() => {
  if (!valid(model.value)) return ''
  const date = fromKey(model.value)
  return `${date.getFullYear()}년 ${date.getMonth() + 1}월 ${date.getDate()}일 (${WEEK[date.getDay()]})`
})

const month = computed(() => {
  const base = fromKey(cursor.value || today)
  return { year: base.getFullYear(), month: base.getMonth() }
})
const days = computed(() => {
  const first = new Date(month.value.year, month.value.month, 1)
  const start = new Date(first)
  start.setDate(1 - first.getDay())
  return Array.from({ length: 42 }, (_, index) => {
    const date = new Date(start)
    date.setDate(start.getDate() + index)
    const key = toKey(date)
    return {
      key,
      day: date.getDate(),
      inMonth: date.getMonth() === month.value.month,
      allowed: allowed(key),
    }
  })
})
const weeks = computed(() =>
  Array.from({ length: 6 }, (_, row) => days.value.slice(row * 7, row * 7 + 7)),
)

function move(by: number, unit: 'day' | 'month') {
  const date = fromKey(cursor.value || today)
  if (unit === 'day') date.setDate(date.getDate() + by)
  else {
    const day = date.getDate()
    date.setDate(1)
    date.setMonth(date.getMonth() + by)
    const last = new Date(date.getFullYear(), date.getMonth() + 1, 0).getDate()
    date.setDate(Math.min(day, last))
  }
  let key = toKey(date)
  if (min && key < min) key = min
  if (max && key > max) key = max
  cursor.value = key
  void nextTick(focusCursor)
}

function focusCursor() {
  panel.value?.querySelector<HTMLButtonElement>(`[data-key="${cursor.value}"]`)?.focus()
}

function place() {
  const rect = trigger.value?.getBoundingClientRect()
  if (!rect) return
  const height = 360
  const room = window.innerHeight - rect.bottom
  above.value = room < height && rect.top > room
  const width = Math.max(rect.width, PANEL_MIN)
  position.value = {
    left: Math.min(rect.left, window.innerWidth - width - 8),
    top: above.value ? rect.top : rect.bottom,
    width,
    wider: width > rect.width,
  }
}

async function show() {
  if (disabled.value || open.value) return
  host.value = trigger.value?.closest('dialog') ?? 'body'
  let start = valid(model.value) ? model.value : today
  if (min && start < min) start = min
  if (max && start > max) start = max
  cursor.value = start
  place()
  open.value = true
  await nextTick()
  focusCursor()
}
function hide(focus = true) {
  open.value = false
  if (focus) trigger.value?.focus()
}
function choose(key: string) {
  if (!allowed(key)) return
  model.value = key
  hide()
}
function clear() {
  model.value = ''
  hide()
}

function onTriggerKeydown(event: KeyboardEvent) {
  if (['ArrowDown', 'Enter', ' '].includes(event.key)) {
    event.preventDefault()
    void show()
  }
}
function onGridKeydown(event: KeyboardEvent) {
  const moves: Record<string, () => void> = {
    ArrowLeft: () => move(-1, 'day'),
    ArrowRight: () => move(1, 'day'),
    ArrowUp: () => move(-7, 'day'),
    ArrowDown: () => move(7, 'day'),
    PageUp: () => move(-1, 'month'),
    PageDown: () => move(1, 'month'),
  }
  if (moves[event.key]) {
    event.preventDefault()
    moves[event.key]!()
  } else if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    choose(cursor.value)
  }
}
function onPanelKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    event.preventDefault()
    event.stopPropagation()
    hide()
  }
}

function onOutside(event: Event) {
  const target = event.target as Node
  if (trigger.value?.contains(target) || panel.value?.contains(target)) return
  hide(false)
}
const follow = (event: Event) => {
  if (panel.value?.contains(event.target as Node)) return
  place()
}
watch(open, (value) => {
  const method = value ? 'addEventListener' : 'removeEventListener'
  document[method]('pointerdown', onOutside, true)
  window[method]('scroll', follow, true)
  window[method]('resize', follow)
})
onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', onOutside, true)
  window.removeEventListener('scroll', follow, true)
  window.removeEventListener('resize', follow)
})
</script>

<template>
  <div class="flex min-w-0 flex-col gap-1" :class="attrs.class">
    <label :for="buttonId" :class="hideLabel ? 'sr-only' : 'text-gray700-label'">{{ label }}</label>
    <button
      :id="buttonId"
      ref="trigger"
      type="button"
      aria-haspopup="dialog"
      :aria-expanded="open"
      :aria-invalid="!!error"
      :aria-describedby="error || hint ? `${id}-message` : undefined"
      :disabled="disabled"
      class="select-soft-base"
      :class="[open && (above ? 'select-open-above' : 'select-open-below')]"
      @click="open ? hide() : show()"
      @keydown="onTriggerKeydown"
    >
      <span class="min-w-0 flex-1 truncate text-left" :class="{ 'text-gray500': !text }">
        {{ text || placeholder }}
      </span>
      <CalendarDays class="size-4 shrink-0 text-gray500" aria-hidden="true" />
    </button>
    <p v-if="error" :id="`${id}-message`" class="text-xs text-red600-error">{{ error }}</p>
    <p v-else-if="hint" :id="`${id}-message`" class="text-gray500-small">{{ hint }}</p>
  </div>
  <Teleport :to="host">
    <div
      v-if="open"
      ref="panel"
      role="dialog"
      :aria-label="`${label} 고르기`"
      class="date-panel-base"
      :class="above ? 'select-list-above' : 'select-list-below'"
      :style="{
        left: `${position.left}px`,
        top: `${position.top}px`,
        width: `${position.width}px`,
      }"
      :data-wider="position.wider || undefined"
      @keydown="onPanelKeydown"
    >
      <div class="flex items-center justify-between gap-2 px-1 pb-2">
        <button
          type="button"
          class="date-nav"
          aria-label="이전 달"
          @click="move(-1, 'month')"
        >
          <ChevronLeft class="size-4" aria-hidden="true" />
        </button>
        <p class="text-sm font-semibold tabular-nums" aria-live="polite">
          {{ month.year }}년 {{ month.month + 1 }}월
        </p>
        <button type="button" class="date-nav" aria-label="다음 달" @click="move(1, 'month')">
          <ChevronRight class="size-4" aria-hidden="true" />
        </button>
      </div>
      <table :id="gridId" role="grid" class="w-full border-collapse" @keydown="onGridKeydown">
        <thead>
          <tr>
            <th
              v-for="(name, index) in WEEK"
              :key="name"
              scope="col"
              class="pb-1 text-center text-xs font-medium"
              :class="index === 0 ? 'text-red600' : 'text-gray500'"
            >
              {{ name }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(week, row) in weeks" :key="row">
            <td
              v-for="day in week"
              :key="day.key"
              role="gridcell"
              :aria-selected="day.key === model"
              class="p-0.5 text-center"
            >
              <button
                type="button"
                class="date-day"
                :data-key="day.key"
                :data-outside="!day.inMonth || undefined"
                :data-today="day.key === today || undefined"
                :aria-label="`${fromKey(day.key).getMonth() + 1}월 ${day.day}일`"
                :disabled="!day.allowed"
                :tabindex="day.key === cursor ? 0 : -1"
                @click="choose(day.key)"
              >
                {{ day.day }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
      <div class="mt-2 flex justify-between px-1">
        <button type="button" class="date-link" @click="clear">지우기</button>
        <button type="button" class="date-link" :disabled="!allowed(today)" @click="choose(today)">
          오늘
        </button>
      </div>
    </div>
  </Teleport>
</template>
