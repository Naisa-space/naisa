<script setup lang="ts">
/**
 * 나이사 글씨 로고 "나이사.". 마침표 자리에 노란 상자 캐릭터(남이사) 얼굴을 넣었다.
 * 글자는 둥근 테두리를 한 번 더 그려 통통하게 보이게 한다. 어두운 바탕에서는 tone="light"를 쓴다.
 */
const { tone = 'dark', height = 34 } = defineProps<{
  tone?: 'dark' | 'light'
  /** 로고 높이(px). 너비는 비율대로 정해진다. */
  height?: number
}>()
</script>

<template>
  <svg
    class="brand-logo"
    :class="`tone-${tone}`"
    viewBox="0 0 144 40"
    :height="height"
    :width="(height * 144) / 40"
    role="img"
    aria-label="나이사"
  >
    <text
      x="2"
      y="31"
      textLength="100"
      lengthAdjust="spacingAndGlyphs"
      class="letters"
      stroke-linejoin="round"
      stroke-linecap="round"
    >
      나이사
    </text>
    <!-- 마침표: 테이프를 붙인 노란 상자 얼굴 -->
    <g class="dot" transform="translate(112 10) rotate(-8 11 14)">
      <rect x="0" y="4" width="22" height="20" rx="6" fill="#ffd94d" />
      <rect x="8" y="4" width="6" height="20" fill="#8cc084" />
      <rect x="0" y="4" width="22" height="20" rx="6" fill="none" class="dot-line" stroke-width="1.6" />
      <circle cx="6.5" cy="15" r="1.6" class="dot-eye" />
      <circle cx="15.5" cy="15" r="1.6" class="dot-eye" />
      <path d="M8.8 18.4 Q11 20.4 13.2 18.4" fill="none" class="dot-line" stroke-width="1.4" stroke-linecap="round" />
      <circle cx="4.2" cy="18.6" r="1.3" fill="#f4a3a3" />
      <circle cx="17.8" cy="18.6" r="1.3" fill="#f4a3a3" />
    </g>
  </svg>
</template>

<style>
/* 로고 글자 서체. 받지 못하면 Pretendard·Spoqa Han Sans Neo로 보인다. */
@import url('https://cdn.jsdelivr.net/gh/wanteddev/wanted-sans@v1.0.3/packages/wanted-sans/fonts/webfonts/variable/split/WantedSansVariable.min.css');
</style>

<style scoped>
.brand-logo {
  display: inline-block;
  overflow: visible;
  vertical-align: middle;
}
.letters {
  font-family: 'Wanted Sans Variable', 'Wanted Sans', 'Pretendard Variable', Pretendard, 'Spoqa Han Sans Neo',
    sans-serif;
  font-size: 30px;
  font-weight: 800;
  letter-spacing: 0;
  paint-order: stroke;
  stroke-width: 1.4px;
}
.tone-dark .letters {
  fill: #173f34;
  stroke: #173f34;
}
.tone-light .letters {
  fill: #ffffff;
  stroke: #ffffff;
}
.dot-line {
  stroke: #173f34;
}
.dot-eye {
  fill: #173f34;
}
.dot {
  transform-box: fill-box;
  transform-origin: center bottom;
}
/* 링크 위에 올리면 상자가 살짝 뛴다. 동작 감소 설정이면 멈춘다. */
:is(a, button):hover > .brand-logo .dot,
.brand-logo:hover .dot {
  animation: hop 0.5s ease;
}
@keyframes hop {
  40% {
    translate: 0 -4px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .dot {
    animation: none !important;
  }
}
</style>
