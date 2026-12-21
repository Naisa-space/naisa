<script setup lang="ts">
import logo from '@/shared/assets/brand-logo.png'
</script>

<template>
  <span class="inline-flex items-center gap-2 text-xl font-bold text-evergreen">
    <!-- 옆에 "나이사" 글자가 있어 그림은 꾸밈으로 둔다. -->
    <img :src="logo" alt="" class="size-8 rounded-button" width="32" height="32" />
    나이사
  </span>
</template>
