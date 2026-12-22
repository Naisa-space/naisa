<script setup lang="ts">
import { CheckCheck } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, onMounted, ref } from 'vue'

import { groupByDay, NotificationItem, useNotificationStore } from '@/entities/notification'
import { useOpenNotification } from '@/features/open-notification'
import { ApiClientError } from '@/shared/api'

/** 사용자와 이사업체가 함께 쓰는 알림 목록 */
const store = useNotificationStore()
const { openingId, notice, open } = useOpenNotification()
const readingAll = ref(false)
const actionError = ref('')
const filters = [{ value: 'all', label: '전체' }, { value: 'unread', label: '읽지 않음' }]
const filter = computed({
  get: () => (store.unreadOnly ? 'unread' : 'all'),
  set: (value) => void store.filter(value === 'unread'),
})
const hasUnread = computed(() => store.items.some((item) => !item.read))
/** 한국 날짜로 묶은 목록(오늘·어제·날짜) */
const groups = computed(() => groupByDay(store.items))

async function readAll(): Promise<void> {
  readingAll.value = true
  actionError.value = ''
  try {
    await store.readAll()
  } catch (cause) {
    actionError.value = cause instanceof ApiClientError ? cause.message : '잠시 후 다시 시도해 주세요.'
  } finally {
    readingAll.value = false
  }
}

onMounted(() => void store.load())
</script>

<template>
  <section aria-labelledby="notifications-title" class="mx-auto max-w-3xl">
    <header class="notifications-head">
      <div class="flex items-center justify-center gap-2">
        <UiBadge variant="role">알림</UiBadge>
        <span class="text-gray500-small">견적 · 매칭 소식</span>
      </div>
      <h1 id="notifications-title" class="notifications-title">알림</h1>
      <p class="text-gray700-sub">견적과 업체 매칭에서 바뀐 일을 알려 드려요.</p>
      <p class="unread-pill" role="status">
        <span class="unread-pill-dot" :class="{ off: !store.unreadCount }" aria-hidden="true" />
        <span>읽지 않은 알림 <strong>{{ store.unreadCount }}</strong>개</span>
      </p>
    </header>

    <div class="toolbar">
      <UiSegmentedControl v-model="filter" label="알림 종류" :options="filters" />
      <UiButton size="sm" variant="outline" :disabled="!hasUnread || readingAll" @click="readAll">
        <CheckCheck class="size-4" aria-hidden="true" />모두 읽음
      </UiButton>
    </div>
    <UiAlert v-if="notice" class="mt-4" variant="warning">{{ notice }}</UiAlert>
    <UiAlert v-if="actionError" class="mt-4" variant="danger">{{ actionError }}</UiAlert>
    <UiAlert v-if="store.status === 'error'" class="mt-4" variant="danger">
      {{ store.errorMessage }}
      <template #action><UiButton size="sm" variant="dangerline" @click="store.load()">다시 시도</UiButton></template>
    </UiAlert>
    <div v-if="store.status === 'loading' && !store.items.length" class="mt-6 grid gap-2" role="status" aria-label="알림을 불러오는 중">
      <UiSkeleton v-for="index in 4" :key="index" class="h-20" />
    </div>
    <UiEmptyState
      v-else-if="store.status === 'ready' && !store.items.length"
      class="card-white-base mt-6 p-10"
      :image="characterClipboard"
      :title="store.unreadOnly ? '읽지 않은 알림이 없어요' : '아직 알림이 없어요'"
      description="견적이 도착하거나 매칭 상태가 바뀌면 여기에 모여요."
    />
    <div v-else class="mt-6 grid gap-6">
      <!-- 한국 날짜로 묶어 오늘·어제·날짜 순으로 보인다. -->
      <section v-for="group in groups" :key="group.key" :aria-labelledby="`day-${group.key}`">
        <h2 :id="`day-${group.key}`" class="day-title">
          {{ group.label }}<span class="day-count">{{ group.items.length }}</span>
        </h2>
        <ul class="notification-list" :aria-label="`${group.label} 알림`">
          <li v-for="item in group.items" :key="item.id">
            <NotificationItem :notification="item" :busy="openingId === item.id" @open="open(item)" />
          </li>
        </ul>
      </section>
    </div>
    <div v-if="store.nextBefore !== null" class="mt-6 text-center">
      <UiButton variant="outline" :disabled="store.status === 'loading'" @click="store.load(true)">더 보기</UiButton>
    </div>
  </section>
</template>

<style scoped>
.notifications-head {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  text-align: center;
}
.notifications-title {
  font-family: 'Wanted Sans Variable', 'Wanted Sans', 'Pretendard Variable', Pretendard, sans-serif;
  font-size: clamp(40px, 6vw, 72px);
  font-weight: 800;
  line-height: 1.05;
  letter-spacing: -0.04em;
  color: var(--color-black);
}
.unread-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  border: 1px solid var(--color-black);
  border-radius: 999px;
  background: var(--color-white);
  padding: 6px 14px;
  font-size: 14px;
  color: var(--color-gray700);
}
.unread-pill strong {
  font-size: 16px;
  font-weight: 800;
  color: var(--color-black);
}
.unread-pill-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--color-evergreen);
  box-shadow: 0 0 0 4px color-mix(in srgb, var(--color-evergreen) 18%, transparent);
}
.unread-pill-dot.off {
  background: var(--color-gray300);
  box-shadow: none;
}
.toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 36px;
}
.day-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 4px 10px;
  font-size: 14px;
  font-weight: 800;
  color: var(--color-black);
}
.day-count {
  border-radius: 999px;
  background: var(--color-gray200);
  padding: 1px 8px;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-gray700);
}
/* 하루치 알림은 한 장의 카드에 줄로 나눠 담는다. */
.notification-list {
  overflow: hidden;
  border: 1px solid var(--color-gray200);
  border-radius: 20px;
  background: var(--color-white);
}
.notification-list > li + li {
  border-top: 1px solid var(--color-gray200);
}
</style>
