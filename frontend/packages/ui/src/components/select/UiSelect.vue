<script setup lang="ts" generic="T extends string | number">
import { Check, ChevronDown } from '@lucide/vue'
import { computed, nextTick, onBeforeUnmount, ref, useAttrs, useId, watch } from 'vue'

import type { SelectOption } from './types'

/**
 * 브라우저 기본 목록 대신 쓰는 선택 상자. 테두리 없이 둥근 사각형으로 보이고,
 * 열면 버튼과 목록이 이어져 하나의 둥근 사각형처럼 보인다.
 * id·class·aria-*·disabled는 버튼에 붙는다. 바깥 <label for>도 그대로 쓸 수 있다.
 * 늘 부모가 준 값을 보여 준다. 고른 값을 반영하지 않으면(실패·취소) 원래 값이 그대로 남는다.
 */
defineOptions({ inheritAttrs: false })
const { options, placeholder, modelValue } = defineProps<{
  options: readonly SelectOption<T>[]
  modelValue?: T
  /** 고른 값이 없을 때 보이는 글자 */
  placeholder?: string
}>()
const emit = defineEmits<{ 'update:modelValue': [value: T]; change: [value: T] }>()
const attrs = useAttrs()

const listId = `${useId()}-list`
const open = ref(false)
const active = ref(-1)
const above = ref(false)
const position = ref({ left: 0, top: 0, width: 0 })
const trigger = ref<HTMLButtonElement>()
const list = ref<HTMLUListElement>()
/** 모달(<dialog>)은 맨 위 층에 떠서 body에 붙인 목록이 그 뒤로 숨는다. 모달 안이면 그 안에 붙인다. */
const host = ref<string | HTMLElement>('body')

const selectedIndex = computed(() => options.findIndex(({ value }) => value === modelValue))
const label = computed(() => options[selectedIndex.value]?.label ?? placeholder ?? '')
const disabled = computed(() => attrs.disabled !== undefined && attrs.disabled !== false)
const LIST_MAX = 280

function place() {
  const rect = trigger.value?.getBoundingClientRect()
  if (!rect) return
  const room = window.innerHeight - rect.bottom
  above.value = room < Math.min(LIST_MAX, options.length * 46 + 14) && rect.top > room
  position.value = {
    left: rect.left,
    top: above.value ? rect.top : rect.bottom,
    width: rect.width,
  }
}

const enabled = (index: number) => index >= 0 && !options[index]?.disabled
function step(from: number, by: 1 | -1) {
  for (let index = from + by; index >= 0 && index < options.length; index += by)
    if (enabled(index)) return index
  return from
}

async function show() {
  if (disabled.value || open.value) return
  host.value = trigger.value?.closest('dialog') ?? 'body'
  place()
  open.value = true
  active.value = enabled(selectedIndex.value) ? selectedIndex.value : step(-1, 1)
  await nextTick()
  scrollToActive()
}
function hide(focus = true) {
  open.value = false
  if (focus) trigger.value?.focus()
}
function choose(index: number) {
  const option = options[index]
  if (!option || option.disabled) return
  if (option.value !== modelValue) {
    emit('update:modelValue', option.value)
    emit('change', option.value)
  }
  hide()
}
function scrollToActive() {
  list.value?.children[active.value]?.scrollIntoView({ block: 'nearest' })
}

/** 글자를 치면 그 글자로 시작하는 다음 항목으로 간다. */
let typed = ''
let typedAt = 0
function typeAhead(key: string) {
  const now = Date.now()
  typed = now - typedAt > 700 ? key : typed + key
  typedAt = now
  const start = typed.length > 1 ? active.value : active.value + 1
  for (let offset = 0; offset < options.length; offset++) {
    const index = (start + offset + options.length) % options.length
    if (enabled(index) && options[index]!.label.toLowerCase().startsWith(typed.toLowerCase())) {
      active.value = index
      if (!open.value) choose(index)
      else scrollToActive()
      return
    }
  }
}

function onKeydown(event: KeyboardEvent) {
  const { key } = event
  if (key === 'Tab') {
    if (open.value) hide(false)
    return
  }
  if (!open.value) {
    if (['ArrowDown', 'ArrowUp', 'Enter', ' '].includes(key)) {
      event.preventDefault()
      void show()
    } else if (key.length === 1 && !event.ctrlKey && !event.metaKey && !event.altKey) {
      typeAhead(key)
    }
    return
  }
  const moves: Record<string, () => number> = {
    ArrowDown: () => step(active.value, 1),
    ArrowUp: () => step(active.value, -1),
    Home: () => step(-1, 1),
    End: () => step(options.length, -1),
  }
  if (moves[key]) {
    event.preventDefault()
    active.value = moves[key]()
    scrollToActive()
  } else if (key === 'Enter' || key === ' ') {
    event.preventDefault()
    choose(active.value)
  } else if (key === 'Escape') {
    event.preventDefault()
    hide()
  } else if (key.length === 1 && !event.ctrlKey && !event.metaKey && !event.altKey) {
    typeAhead(key)
  }
}

function onOutside(event: Event) {
  const target = event.target as Node
  if (trigger.value?.contains(target) || list.value?.contains(target)) return
  hide(false)
}
// 목록은 body에 붙으므로 화면이 움직이면 버튼을 따라가게 다시 놓는다.
const follow = (event: Event) => {
  if (list.value?.contains(event.target as Node)) return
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
  <button
    ref="trigger"
    type="button"
    role="combobox"
    aria-haspopup="listbox"
    :aria-expanded="open"
    :aria-controls="open ? listId : undefined"
    :aria-activedescendant="open && active >= 0 ? `${listId}-${active}` : undefined"
    v-bind="$attrs"
    class="select-soft-base"
    :class="[open && (above ? 'select-open-above' : 'select-open-below')]"
    @click="open ? hide() : show()"
    @keydown="onKeydown"
  >
    <span class="min-w-0 flex-1 truncate text-left" :class="{ 'text-gray500': selectedIndex < 0 }">
      {{ label }}
    </span>
    <span v-if="options[selectedIndex]?.hint" class="shrink-0 text-xs font-normal text-gray500">
      {{ options[selectedIndex]?.hint }}
    </span>
    <ChevronDown
      class="size-4 shrink-0 text-gray500 transition-transform duration-150"
      :class="{ 'rotate-180': open }"
      aria-hidden="true"
    />
  </button>
  <Teleport :to="host">
    <ul
      v-if="open"
      :id="listId"
      ref="list"
      role="listbox"
      class="select-list-base"
      :class="above ? 'select-list-above' : 'select-list-below'"
      :style="{
        left: `${position.left}px`,
        top: `${position.top}px`,
        width: `${position.width}px`,
        maxHeight: `${LIST_MAX}px`,
      }"
    >
      <li
        v-for="(option, index) in options"
        :id="`${listId}-${index}`"
        :key="String(option.value)"
        role="option"
        :aria-selected="index === selectedIndex"
        :aria-disabled="option.disabled || undefined"
        class="select-option"
        :data-active="index === active || undefined"
        @pointermove="enabled(index) && (active = index)"
        @click="choose(index)"
      >
        <span class="min-w-0 flex-1 truncate">{{ option.label }}</span>
        <span v-if="option.hint" class="shrink-0 text-xs font-normal text-gray500">
          {{ option.hint }}
        </span>
        <Check v-if="index === selectedIndex" class="size-4 shrink-0" aria-hidden="true" />
      </li>
    </ul>
  </Teleport>
</template>
