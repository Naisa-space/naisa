<script setup lang="ts">
import { formatDateTime } from '@/entities/partner'

import type { ServiceNotification } from '../model/types'

/** 알림 한 줄. 누르면 open을 알리고, 읽음 처리와 이동은 쓰는 쪽이 정한다. */
defineProps<{ notification: ServiceNotification; busy?: boolean }>()
defineEmits<{ open: [] }>()
</script>

<template>
  <button
    type="button"
    class="card-white-base flex w-full items-start gap-3 p-5 text-left hover:bg-gray100"
    :class="{ 'bg-green50': !notification.read }"
    :disabled="busy"
    :data-testid="`notification-${notification.id}`"
    @click="$emit('open')"
  >
    <span
      class="mt-2 size-2 shrink-0 rounded-full"
      :class="notification.read ? 'bg-transparent' : 'bg-evergreen'"
      aria-hidden="true"
    />
    <span class="min-w-0">
      <strong class="block text-black-h4">
        <span v-if="!notification.read" class="sr-only">읽지 않음 </span>{{ notification.title }}
      </strong>
      <span class="mt-1 block text-gray700-psm">{{ notification.body }}</span>
      <span class="mt-1 block text-gray500-small">{{ formatDateTime(notification.createdAt) }}</span>
    </span>
  </button>
</template>
