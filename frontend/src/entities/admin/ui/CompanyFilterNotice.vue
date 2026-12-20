<script setup lang="ts">
import { UiButton } from '@naisa/ui'

/** 업체별 통계에서 넘어와 한 업체만 보고 있다는 안내와 해제 */
defineProps<{ companyId: number }>()
defineEmits<{ clear: [] }>()
</script>

<template>
  <p class="mt-3 flex items-center gap-2 text-gray700-psm" data-testid="company-filter">
    업체 #{{ companyId }}만 보고 있어요.
    <UiButton size="sm" variant="ghost" @click="$emit('clear')">업체 조건 지우기</UiButton>
  </p>
</template>
