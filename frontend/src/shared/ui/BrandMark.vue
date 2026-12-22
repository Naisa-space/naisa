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
    viewBox="6 12 108 96"
    :width="size"
    :height="size"
    :role="decorative ? undefined : 'img'"
    :aria-hidden="decorative ? 'true' : undefined"
    :aria-label="decorative ? undefined : '나이사'"
  >
    <!-- 지붕: 두 친구 뒤로 지나간다 -->
    <path
      d="M14 64 L60 27 L106 64"
      fill="none"
      stroke="#2e6152"
      stroke-width="12"
      stroke-linecap="round"
      stroke-linejoin="round"
    />
    <!-- 살구색 친구: 바닥을 노란 상자와 맞춘다 -->
    <rect x="58" y="58" width="40" height="38" rx="11" fill="#f7a07e" />
    <rect x="72" y="58" width="12" height="9" rx="2" fill="#7fa86f" />
    <path d="M67 76 q3 -3 6 0" fill="none" stroke="#2e4a3f" stroke-width="2.2" stroke-linecap="round" />
    <path d="M83 76 q3 -3 6 0" fill="none" stroke="#2e4a3f" stroke-width="2.2" stroke-linecap="round" />
    <path d="M74 82 q4 3.5 8 0" fill="none" stroke="#2e4a3f" stroke-width="2.2" stroke-linecap="round" />
    <circle cx="91" cy="82" r="2.6" fill="#f17f6b" opacity="0.6" />
    <!-- 노란 상자: 조금 더 크고 앞에 선다 -->
    <rect x="22" y="47" width="42" height="49" rx="11" fill="#ffd25c" />
    <rect x="37" y="47" width="12" height="10" rx="2" fill="#7fa86f" />
    <circle cx="35" cy="70" r="2.5" fill="#2e4a3f" />
    <circle cx="51" cy="70" r="2.5" fill="#2e4a3f" />
    <path d="M38.5 76 q4.5 4 9 0" fill="none" stroke="#2e4a3f" stroke-width="2.2" stroke-linecap="round" />
    <circle cx="29.5" cy="76" r="2.8" fill="#f4a3a3" opacity="0.8" />
    <circle cx="56.5" cy="76" r="2.8" fill="#f4a3a3" opacity="0.8" />
  </svg>
</template>
