<script setup lang="ts">
import {
  BadgeCheck,
  CalendarClock,
  ChevronRight,
  CircleAlert,
  FileText,
  Handshake,
  ReceiptText,
} from '@lucide/vue'
import { computed } from 'vue'

import { formatDateTime } from '@/entities/partner'

import { KIND_LABEL, notificationKind, relativeTime, type NotificationKind } from '../lib/display'
import type { ServiceNotification } from '../model/types'

/** 알림 한 줄. 누르면 open을 알리고, 읽음 처리와 이동은 쓰는 쪽이 정한다. */
const { notification } = defineProps<{ notification: ServiceNotification; busy?: boolean }>()
defineEmits<{ open: [] }>()

const ICON: Record<NotificationKind, typeof FileText> = {
  quote: FileText,
  offer: ReceiptText,
  match: Handshake,
  good: BadgeCheck,
  bad: CircleAlert,
  reminder: CalendarClock,
}
const kind = computed(() => notificationKind(notification.type))
</script>

<template>
  <button
    type="button"
    class="notification group"
    :class="[`kind-${kind}`, { unread: !notification.read }]"
    :disabled="busy"
    :data-testid="`notification-${notification.id}`"
    @click="$emit('open')"
  >
    <span class="icon-tile" aria-hidden="true">
      <component :is="ICON[kind]" class="size-5" />
    </span>
    <span class="min-w-0 flex-1">
      <span class="flex items-center gap-2">
        <span class="kind-label">{{ KIND_LABEL[kind] }}</span>
        <span v-if="!notification.read" class="unread-dot" aria-hidden="true" />
      </span>
      <strong class="mt-1 block truncate text-base font-bold text-black">
        <span v-if="!notification.read" class="sr-only">읽지 않음 </span>{{ notification.title }}
      </strong>
      <span class="mt-0.5 line-clamp-2 block text-sm text-gray700">{{ notification.body }}</span>
    </span>
    <span class="flex shrink-0 flex-col items-end gap-2 self-stretch">
      <time
        class="text-xs font-medium whitespace-nowrap text-gray500"
        :datetime="notification.createdAt"
        :title="formatDateTime(notification.createdAt)"
      >
        {{ relativeTime(notification.createdAt) }}
      </time>
      <ChevronRight class="chevron mt-auto size-4 text-gray400" aria-hidden="true" />
    </span>
  </button>
</template>

<style scoped>
.notification {
  position: relative;
  display: flex;
  width: 100%;
  align-items: flex-start;
  gap: 14px;
  padding: 18px 20px;
  text-align: left;
  transition: background 0.15s ease;
}
.notification:hover {
  background: var(--color-gray100);
}
.notification:disabled {
  cursor: progress;
  opacity: 0.6;
}
/* 읽지 않은 알림은 연한 초록 바탕과 왼쪽 막대로 표시한다. */
.notification.unread {
  background: color-mix(in srgb, var(--color-green50) 70%, white);
}
.notification.unread::before {
  content: '';
  position: absolute;
  inset: 14px auto 14px 0;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--color-evergreen);
}
.icon-tile {
  display: flex;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
}
.kind-label {
  font-size: 12px;
  font-weight: 700;
}
.unread-dot {
  width: 6px;
  height: 6px;
  border-radius: 999px;
  background: var(--color-evergreen);
}
.chevron {
  transition: translate 0.15s ease;
}
.notification:hover .chevron {
  translate: 2px 0;
}
.kind-quote .icon-tile,
.kind-match .icon-tile {
  background: var(--color-green50);
  color: var(--color-evergreen);
}
.kind-quote .kind-label,
.kind-match .kind-label {
  color: var(--color-evergreen);
}
.kind-offer .icon-tile {
  background: #fff4cc;
  color: #a06b00;
}
.kind-offer .kind-label {
  color: #8a5c00;
}
.kind-good .icon-tile {
  background: #dff2e6;
  color: #1f7a4a;
}
.kind-good .kind-label {
  color: #1f7a4a;
}
.kind-bad .icon-tile {
  background: #fde8e8;
  color: #c03636;
}
.kind-bad .kind-label {
  color: #b42d2d;
}
.kind-reminder .icon-tile {
  background: #e6efff;
  color: #2f5fb3;
}
.kind-reminder .kind-label {
  color: #2f5fb3;
}
@media (prefers-reduced-motion: reduce) {
  .chevron {
    transition: none;
  }
}
</style>
