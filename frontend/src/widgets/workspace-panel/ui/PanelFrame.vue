<script setup lang="ts">
defineProps<{ title: string }>()
</script>

<template>
  <!-- 제목 → (탭) → 스크롤되는 본문 → 고정 하단.
       머리글 높이와 스크롤바 자리를 고정해, 머리글 버튼이나 스크롤바가 생겨도 본문이 밀리지 않게 한다. -->
  <section :aria-label="title" class="flex h-full min-h-0 flex-col bg-white">
    <header class="flex min-h-16 items-center justify-between gap-2 px-6 pt-5 pb-3">
      <h2 class="min-w-0 truncate text-black-h2">{{ title }}</h2>
      <slot name="header" />
    </header>
    <slot name="tabs" />
    <div class="min-h-0 flex-1 overflow-y-auto px-6 pb-6 [scrollbar-gutter:stable]"><slot /></div>
    <footer v-if="$slots.footer" class="border-t border-gray200 px-6 py-4">
      <slot name="footer" />
    </footer>
  </section>
</template>
