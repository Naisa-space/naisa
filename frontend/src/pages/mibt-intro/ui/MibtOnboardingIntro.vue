<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ArrowRight, ListChecks, Sparkles, Timer } from '@lucide/vue'

import { UiAlert, UiButton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'

import { MIBT_TYPE_PREVIEWS } from '@/entities/mibt'
import { backendUrl } from '@/shared/config'

defineProps<{ skipping?: boolean; errorMessage?: string }>()
const emit = defineEmits<{ start: []; skip: [] }>()

const types = MIBT_TYPE_PREVIEWS
/** 카드 사이를 룰렛처럼 도는 하이라이트. 움직임 줄이기 설정이면 멈춘다. */
const spotlight = ref(0)
let timer: ReturnType<typeof setInterval> | undefined

onMounted(() => {
  if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return
  timer = setInterval(() => {
    spotlight.value = (spotlight.value + 5) % types.length
  }, 1100)
})
onBeforeUnmount(() => clearInterval(timer))

const tilts = ['-rotate-2', 'rotate-1', '-rotate-1', 'rotate-2']
</script>

<template>
  <div class="grid items-center gap-10 lg:grid-cols-[1fr_1.15fr] lg:gap-14">
    <section aria-labelledby="mibt-onboarding-title" class="max-lg:text-center">
      <p class="inline-flex items-center gap-1.5 rounded-full bg-white/80 px-3 py-1 text-sm font-bold text-evergreen shadow-sm">
        <Sparkles class="size-4" aria-hidden="true" />
        STEP 1 · MIBT 취향 찾기
      </p>
      <h1 id="mibt-onboarding-title" class="text-black-display mt-5 leading-tight">
        먼저 내
        <span class="marker">공간 취향</span>을<br />
        알아볼까요?
      </h1>
      <p class="text-gray700-sub mt-4 max-w-lg max-lg:mx-auto">
        10개 질문에 답하면 12가지 유형 중 나와 닮은 집 유형과 어울리는 스타일·색상을 알려 드려요.
      </p>

      <ul class="mt-6 flex flex-wrap gap-2 max-lg:justify-center" aria-label="검사 안내">
        <li class="chip"><Timer class="size-4" aria-hidden="true" />약 2분</li>
        <li class="chip"><ListChecks class="size-4" aria-hidden="true" />10문항</li>
        <li class="chip"><Sparkles class="size-4" aria-hidden="true" />12가지 유형</li>
      </ul>

      <UiAlert v-if="errorMessage" variant="danger" class="mt-6">{{ errorMessage }}</UiAlert>

      <div class="mt-8 flex flex-col gap-3 sm:max-w-sm max-lg:mx-auto">
        <UiButton size="lg" class="group w-full" :disabled="skipping" @click="emit('start')">
          내 취향 찾으러 가기
          <ArrowRight class="size-5 transition-transform group-hover:translate-x-1" aria-hidden="true" />
        </UiButton>
        <UiButton variant="ghost" :loading="skipping" loading-text="저장하는 중…" @click="emit('skip')">다음에 할게요</UiButton>
        <p class="text-gray500-small text-center">건너뛰어도 내 정보에서 언제든 다시 검사할 수 있어요.</p>
      </div>
    </section>

    <section aria-label="12가지 MIBT 유형 미리 보기">
      <ul class="grid grid-cols-3 gap-3 sm:grid-cols-4">
        <li
          v-for="(type, index) in types"
          :key="type.id"
          class="type-card"
          :class="[tilts[index % tilts.length], { 'is-lit': spotlight === index, 'max-sm:hidden': index >= 9 }]"
        >
          <img :src="backendUrl(type.imageUrl)" :alt="`${type.style} 인테리어`" loading="lazy" class="aspect-[4/3] w-full rounded-lg object-cover" />
          <p class="mt-1.5 line-clamp-1 text-[11px] font-bold text-black sm:text-xs">{{ type.name }}</p>
          <p class="line-clamp-1 text-[10px] text-gray500 sm:text-[11px]">{{ type.style }}</p>
        </li>
      </ul>
      <div class="pointer-events-none mt-1 flex items-end justify-end gap-1 pr-2" aria-hidden="true">
        <p class="bubble mb-14">이 중에 나는<br />어떤 집 사람일까?</p>
        <img :src="characterClipboard" alt="" width="120" height="120" class="bob relative z-10 w-24 drop-shadow-md sm:w-28" />
      </div>
    </section>
  </div>
</template>

<style scoped>
.marker {
  background: linear-gradient(transparent 58%, color-mix(in srgb, var(--color-beechnut) 75%, transparent) 58%);
  padding: 0 0.1em;
}
.chip {
  display: inline-flex;
  align-items: center;
  gap: 0.375rem;
  border-radius: 9999px;
  border: 1px solid var(--color-gray200);
  background: var(--color-white);
  padding: 0.375rem 0.75rem;
  font-size: 0.875rem;
  font-weight: 700;
  color: var(--color-gray700);
}
.type-card {
  border-radius: 0.875rem;
  background: var(--color-white);
  padding: 0.375rem 0.375rem 0.5rem;
  box-shadow: 0 6px 16px -8px rgb(17 17 17 / 0.25);
  transition: transform 0.35s ease, box-shadow 0.35s ease, outline-color 0.35s ease;
  outline: 3px solid transparent;
  outline-offset: 2px;
}
.type-card:hover,
.type-card.is-lit {
  transform: translateY(-6px) rotate(0deg) scale(1.06);
  box-shadow: 0 14px 28px -12px rgb(46 97 82 / 0.55);
  outline-color: var(--color-fairgreen);
  z-index: 1;
}
.bubble {
  position: relative;
  border-radius: 1rem;
  background: var(--color-evergreen);
  padding: 0.5rem 0.75rem;
  font-size: 0.8125rem;
  font-weight: 700;
  line-height: 1.3;
  color: var(--color-white);
  box-shadow: 0 8px 18px -10px rgb(17 17 17 / 0.5);
}
.bubble::after {
  content: '';
  position: absolute;
  bottom: -6px;
  right: 14px;
  border: 7px solid transparent;
  border-top-color: var(--color-evergreen);
  border-bottom: 0;
}
.bob {
  animation: bob 2.4s ease-in-out infinite;
}
@keyframes bob {
  0%, 100% { transform: translateY(0) rotate(-3deg); }
  50% { transform: translateY(-8px) rotate(3deg); }
}
@media (prefers-reduced-motion: reduce) {
  .bob { animation: none; }
  .type-card { transition: none; }
}
</style>
