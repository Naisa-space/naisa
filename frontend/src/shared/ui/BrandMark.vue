<script setup lang="ts">
/**
 * 나이사 그림 로고: 초록 지붕 아래 노란 상자와 살구색 상자 친구. 크기를 키워도 깨지지 않게 SVG로 그렸다.
 */
const { size = 96, decorative = true } = defineProps<{
  /** 한 변 길이(px) */
  size?: number
  /** 옆에 "나이사" 글자가 있으면 true(기본). 그림만 있으면 false로 두어 이름을 읽게 한다. */
  decorative?: boolean
}>()
</script>

<template>
  <svg
    viewBox="0 0 120 120"
    :width="size"
    :height="size"
    :role="decorative ? undefined : 'img'"
    :aria-hidden="decorative ? 'true' : undefined"
    :aria-label="decorative ? undefined : '나이사'"
  >
    <!-- 지붕 -->
    <path
      d="M15 60 L60 25 L105 60"
      fill="none"
      stroke="#2e6152"
      stroke-width="13"
      stroke-linecap="round"
      stroke-linejoin="round"
    />
    <!-- 살구색 친구(뒤) -->
    <g transform="rotate(4 77 76)">
      <rect x="57" y="57" width="40" height="38" rx="11" fill="#f7a07e" />
      <path d="M71 57 h12 v8 a2 2 0 0 1 -2 2 h-8 a2 2 0 0 1 -2 -2 z" fill="#7fa86f" />
      <path d="M66 75 q3 -3 6 0" fill="none" stroke="#2e4a3f" stroke-width="2" stroke-linecap="round" />
      <path d="M82 75 q3 -3 6 0" fill="none" stroke="#2e4a3f" stroke-width="2" stroke-linecap="round" />
      <path d="M73 81 q4 3.5 8 0" fill="none" stroke="#2e4a3f" stroke-width="2" stroke-linecap="round" />
      <circle cx="64" cy="81" r="2.6" fill="#f17f6b" opacity="0.7" />
      <circle cx="90" cy="81" r="2.6" fill="#f17f6b" opacity="0.7" />
    </g>
    <!-- 노란 상자(앞) -->
    <g transform="rotate(-4 43 70)">
      <rect x="22" y="45" width="42" height="50" rx="11" fill="#ffd25c" stroke="#ffffff" stroke-width="2.5" />
      <path d="M37 45 h12 v10 a2 2 0 0 1 -2 2 h-8 a2 2 0 0 1 -2 -2 z" fill="#7fa86f" />
      <circle cx="35" cy="69" r="2.4" fill="#2e4a3f" />
      <circle cx="51" cy="69" r="2.4" fill="#2e4a3f" />
      <path d="M38.5 75 q4.5 4 9 0" fill="none" stroke="#2e4a3f" stroke-width="2.2" stroke-linecap="round" />
      <circle cx="30" cy="75" r="2.8" fill="#f4a3a3" opacity="0.8" />
      <circle cx="56" cy="75" r="2.8" fill="#f4a3a3" opacity="0.8" />
    </g>
  </svg>
</template>
