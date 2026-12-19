<script setup lang="ts">
import { UiAlert, UiButton, UiEmptyState, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, onMounted, ref } from 'vue'

import { NotificationItem, type ServiceNotification, useNotificationStore } from '@/entities/notification'
import { ApiClientError } from '@/shared/api'

/** 사용자와 이사업체가 함께 쓰는 알림 목록 */
const store = useNotificationStore()
const openingId = ref<number | null>(null)
const readingAll = ref(false)
const actionError = ref('')
const filters = [{ value: 'all', label: '전체' }, { value: 'unread', label: '읽지 않음' }]
const filter = computed({
  get: () => (store.unreadOnly ? 'unread' : 'all'),
  set: (value) => void store.filter(value === 'unread'),
})
const hasUnread = computed(() => store.items.some((item) => !item.read))

/** 실패하면 이유를 보여 주고 알림은 읽지 않은 채로 둔다. */
async function run(action: () => Promise<void>): Promise<void> {
  actionError.value = ''
  try {
    await action()
  } catch (cause) {
    actionError.value = cause instanceof ApiClientError ? cause.message : '잠시 후 다시 시도해 주세요.'
  }
}

async function open(notification: ServiceNotification): Promise<void> {
  if (openingId.value !== null) return
  openingId.value = notification.id
  await run(() => store.read(notification.id))
  openingId.value = null
}

async function readAll(): Promise<void> {
  readingAll.value = true
  await run(store.readAll)
  readingAll.value = false
}

onMounted(() => void store.load())
</script>

<template>
  <section aria-labelledby="notifications-title" class="mx-auto max-w-3xl">
    <h1 id="notifications-title" class="text-black-h1">알림</h1>
    <p class="mt-2 text-gray700-sub">견적과 업체 매칭에서 바뀐 일을 알려 드려요.</p>
    <div class="mt-6 flex flex-wrap items-center justify-between gap-3">
      <UiSegmentedControl v-model="filter" label="알림 종류" :options="filters" />
      <UiButton size="sm" variant="outline" :disabled="!hasUnread || readingAll" @click="readAll">모두 읽음</UiButton>
    </div>
    <UiAlert v-if="actionError" class="mt-4" variant="danger">{{ actionError }}</UiAlert>
    <UiAlert v-if="store.status === 'error'" class="mt-4" variant="danger">
      {{ store.errorMessage }}
      <template #action><UiButton size="sm" variant="dangerline" @click="store.load()">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-if="store.status === 'loading' && !store.items.length" class="mt-4 h-64" />
    <UiEmptyState
      v-else-if="store.status === 'ready' && !store.items.length"
      class="card-white-base mt-4 p-10"
      :image="characterClipboard"
      :title="store.unreadOnly ? '읽지 않은 알림이 없어요' : '아직 알림이 없어요'"
      description="견적이 도착하거나 매칭 상태가 바뀌면 여기에 모여요."
    />
    <ul v-else class="mt-4 grid gap-3" aria-label="알림 목록">
      <li v-for="item in store.items" :key="item.id">
        <NotificationItem :notification="item" :busy="openingId === item.id" @open="open(item)" />
      </li>
    </ul>
    <div v-if="store.nextBefore !== null" class="mt-4 text-center">
      <UiButton variant="outline" :disabled="store.status === 'loading'" @click="store.load(true)">더 보기</UiButton>
    </div>
  </section>
</template>
