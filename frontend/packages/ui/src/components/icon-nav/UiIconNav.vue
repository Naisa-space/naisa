<script setup lang="ts">
/**
 * 3D 아이콘 버튼의 겉모양. 이름은 hover·키보드 포커스에서 보인다.
 * 이동은 감싸는 RouterLink/button이 맡고, 그 요소에 `group`과 aria-label을 준다.
 */
defineProps<{ src: string; label: string; active?: boolean }>()
</script>

<template>
  <span class="relative flex size-14 items-center justify-center rounded-card">
    <img
      :src="src"
      alt=""
      width="96"
      height="96"
      draggable="false"
      class="size-12 object-contain transition-transform duration-200 group-hover:-translate-y-0.5 group-hover:scale-110 group-focus-visible:scale-110"
    />
    <span
      v-if="active"
      class="absolute -bottom-1 h-1 w-5 rounded-full bg-evergreen"
      aria-hidden="true"
    />
    <span
      role="tooltip"
      class="pointer-events-none absolute top-full left-1/2 z-20 mt-2 -translate-x-1/2 rounded-button bg-black px-2 py-1 text-xs font-medium whitespace-nowrap text-white opacity-0 transition-opacity group-hover:opacity-100 group-focus-visible:opacity-100"
    >
      {{ label }}
    </span>
  </span>
</template>
