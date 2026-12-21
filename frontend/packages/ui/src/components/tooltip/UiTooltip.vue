<script setup lang="ts">
/**
 * 브라우저 기본 title 말풍선 대신 쓰는 짧은 안내. 마우스를 올리거나 키보드로 안쪽에 포커스가 오면 아래에 뜬다.
 * 스크롤 목록 안에서도 잘리지 않도록 보일 때만 body(모달 안이면 그 dialog)에 고정 위치로 띄운다.
 * 글자는 화면 안내용이라 읽기 프로그램에는 숨긴다. 이름은 안쪽 요소의 aria-label 등으로 따로 알린다.
 */
import { onBeforeUnmount, ref, useTemplateRef } from 'vue'

defineProps<{ text: string }>()

const GAP = 6
const EDGE = 8
const anchor = useTemplateRef<HTMLElement>('anchor')
const bubble = useTemplateRef<HTMLElement>('bubble')
const target = ref<HTMLElement | string>('body')
const position = ref<{ top: number; left: number }>()

function show() {
  const element = anchor.value
  if (!element) return
  const rect = element.getBoundingClientRect()
  target.value = element.closest('dialog') ?? 'body'
  position.value = { top: rect.bottom + GAP, left: rect.left + rect.width / 2 }
  // 화면 가장자리에서 잘리지 않게 그린 뒤 한 번 옮긴다.
  requestAnimationFrame(() => {
    const width = bubble.value?.offsetWidth
    if (!position.value || !width) return
    const half = width / 2
    const left = Math.min(
      Math.max(position.value.left, EDGE + half),
      window.innerWidth - EDGE - half,
    )
    position.value = { ...position.value, left }
  })
}
/** 마우스로 눌러 생긴 포커스에는 띄우지 않는다(키보드 포커스만). */
function onFocusIn(event: FocusEvent) {
  if (event.target instanceof Element && event.target.matches(':focus-visible')) show()
}
function hide(event?: FocusEvent) {
  if (event?.relatedTarget instanceof Node && anchor.value?.contains(event.relatedTarget)) return
  position.value = undefined
}

onBeforeUnmount(() => hide())
</script>

<template>
  <span
    ref="anchor"
    class="inline-flex"
    @pointerenter="show"
    @pointerleave="hide()"
    @focusin="onFocusIn"
    @focusout="hide"
    @pointerdown="hide()"
  >
    <slot />
    <Teleport v-if="position" :to="target">
      <span
        ref="bubble"
        aria-hidden="true"
        class="pointer-events-none fixed z-50 -translate-x-1/2 rounded-button bg-black px-2 py-1 text-xs font-medium whitespace-nowrap text-white"
        :style="{ top: `${position.top}px`, left: `${position.left}px` }"
      >
        {{ text }}
      </span>
    </Teleport>
  </span>
</template>
