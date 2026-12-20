<script setup lang="ts">
import { UiAlert, UiButton } from '@naisa/ui'

import type { AdminFailure } from '../lib/listQuery'

/** 관리자 조회 실패 안내. 권한이 없거나 대상이 없으면 다시 시도를 권하지 않는다. */
defineProps<{ failure: AdminFailure; subject: string }>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <UiAlert v-if="failure.kind === 'FORBIDDEN'" variant="warning" data-testid="admin-forbidden">
    관리자만 볼 수 있어요. 권한이 바뀌었다면 다시 로그인해 주세요.
  </UiAlert>
  <UiAlert v-else-if="failure.kind === 'NOT_FOUND'" variant="info">{{ subject }} 정보를 찾을 수 없어요.</UiAlert>
  <UiAlert v-else-if="failure.kind === 'INVALID'" variant="warning">{{ failure.message }}</UiAlert>
  <UiAlert v-else variant="danger">
    {{ subject }} 정보를 불러오지 못했어요.
    <template #action><UiButton size="sm" variant="dangerline" @click="$emit('retry')">다시 시도</UiButton></template>
  </UiAlert>
</template>
