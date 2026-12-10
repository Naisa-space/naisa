<script setup lang="ts">
/** 빈 상태: 캐릭터 하나, 상황 설명, 다음 행동 하나. */
const { imageHeight = 140 } = defineProps<{
  image: string
  title: string
  description?: string
  imageHeight?: number
}>()
</script>

<template>
  <div class="flex flex-col items-center text-center">
    <img :src="image" alt="" class="object-contain" :style="{ height: `${imageHeight}px` }" />
    <p class="mt-4 text-black-h3">{{ title }}</p>
    <p v-if="description" class="mt-1 max-w-80 text-gray700-psm">{{ description }}</p>
    <div v-if="$slots.default" class="mt-6"><slot /></div>
  </div>
</template>
