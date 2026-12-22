<script setup lang="ts">
import logo from '@/shared/assets/brand-logo.png'

/**
 * 나이사 로고: 기존 그림 로고 + 굴곡 없는 둥근 고딕 "나이사." 글자.
 * 어두운 바탕에서는 tone="light"를 쓴다.
 */
const { tone = 'dark', height = 34 } = defineProps<{
  tone?: 'dark' | 'light'
  /** 로고 높이(px). 그림과 글자 크기가 이 값을 따른다. */
  height?: number
}>()
</script>

<template>
  <span class="brand-logo" :class="`tone-${tone}`" :style="{ '--logo-height': `${height}px` }">
    <!-- 옆에 "나이사." 글자가 있어 그림은 꾸밈으로 둔다. -->
    <img :src="logo" alt="" class="mark" :width="height" :height="height" />
    <span class="letters">나이사.</span>
  </span>
</template>

<style>
/* 로고 글자 서체: 굴곡 없이 획 두께가 고른 둥근 고딕(나눔스퀘어라운드 ExtraBold). 받지 못하면 Pretendard로 보인다. */
@import url('https://hangeul.pstatic.net/hangeul_static/css/nanum-square-round.css');
</style>

<style scoped>
.brand-logo {
  display: inline-flex;
  align-items: center;
  gap: calc(var(--logo-height) * 0.24);
  vertical-align: middle;
  line-height: 1;
}
.mark {
  width: var(--logo-height);
  height: var(--logo-height);
  border-radius: calc(var(--logo-height) * 0.28);
  object-fit: cover;
}
.letters {
  font-family: NanumSquareRoundEB, NanumSquareRound, 'Pretendard Variable', Pretendard, sans-serif;
  font-size: calc(var(--logo-height) * 0.64);
  font-weight: 800;
  letter-spacing: 0.02em;
  /* 같은 색 테두리를 한 번 더 둘러 글자를 통통하게 만든다. 자간을 조금 넓혀 획이 붙지 않게 한다. */
  -webkit-text-stroke: calc(var(--logo-height) * 0.07) currentColor;
  paint-order: stroke fill;
  transition: translate 0.2s ease;
}
.tone-dark .letters {
  color: #173f34;
}
.tone-light .letters {
  color: #ffffff;
}
/* 링크 위에 올리면 글자가 살짝 뛴다. 동작 감소 설정이면 멈춘다. */
:is(a, button):hover > .brand-logo .letters,
.brand-logo:hover .letters {
  translate: 0 -2px;
}
@media (prefers-reduced-motion: reduce) {
  .letters {
    transition: none;
  }
}
</style>
