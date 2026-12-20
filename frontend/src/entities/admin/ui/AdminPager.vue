<script setup lang="ts">
import { UiButton } from '@naisa/ui'

/** 관리자 목록의 쪽 이동. page는 0부터 센다. */
defineProps<{ page: number; totalPages: number; label: string }>()
defineEmits<{ go: [page: number] }>()
</script>

<template>
  <nav v-if="totalPages > 1 || page > 0" class="mt-4 flex items-center justify-center gap-3" :aria-label="`${label} 페이지`">
    <UiButton size="sm" variant="outline" :disabled="page === 0" @click="$emit('go', page - 1)">이전</UiButton>
    <span class="text-gray700-psm">{{ page + 1 }} / {{ Math.max(totalPages, 1) }}</span>
    <UiButton size="sm" variant="outline" :disabled="page + 1 >= totalPages" @click="$emit('go', page + 1)">다음</UiButton>
  </nav>
</template>
