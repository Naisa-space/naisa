<script setup lang="ts">
/**
 * 브라우저 기본 title 말풍선 대신 쓰는 짧은 안내. 마우스를 올리거나 키보드로 안쪽에 포커스가 오면 아래에 뜬다.
 * 글자는 화면 안내용이라 읽기 프로그램에는 숨긴다. 이름은 안쪽 요소의 aria-label 등으로 따로 알린다.
 */
defineProps<{ text: string }>()
</script>

<template>
  <span class="group/tooltip relative inline-flex">
    <slot />
    <span
      aria-hidden="true"
      class="pointer-events-none absolute top-full left-1/2 z-20 mt-1.5 -translate-x-1/2 rounded-button bg-black px-2 py-1 text-xs font-medium whitespace-nowrap text-white opacity-0 transition-opacity group-focus-within/tooltip:opacity-100 group-hover/tooltip:opacity-100"
    >
      {{ text }}
    </span>
  </span>
</template>
