<script setup lang="ts">
import fengshui from '@/shared/assets/character-fengshui.webp'

/**
 * 풍수 선생 차림의 남이사(3D 상자 캐릭터에 갓을 쓰고 패철을 든 그림). 챗봇 프로젝트 탭에서 쓴다.
 * 그림은 기존 3D 캐릭터(character-wave) 위에 Three.js로 그린 갓과 패철을 합쳐 만들었다.
 */
const { size = 112, decorative = true } = defineProps<{
  /** 높이(px). 그림은 정사각형이다. */
  size?: number
  /** 옆에 이름이 함께 보이면 true(기본). 그림만 있으면 false로 두어 이름을 읽게 한다. */
  decorative?: boolean
}>()
</script>

<template>
  <img
    :src="fengshui"
    :alt="decorative ? '' : '풍수 선생 남이사'"
    :width="size"
    :height="size"
    class="inline-block object-contain"
    :style="{ width: `${size}px`, height: `${size}px` }"
  />
</template>
