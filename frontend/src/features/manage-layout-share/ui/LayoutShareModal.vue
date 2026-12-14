<script setup lang="ts">
import { UiAlert, UiButton, UiModal, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import {
  fetchLatestLayoutShare,
  issueLayoutShare,
  type IssuedLayoutShare,
  type LayoutShareStatus,
} from '@/entities/layout-share'
import { useVersionStore } from '@/entities/workspace'

const { projectId } = defineProps<{ projectId: number }>()
const open = defineModel<boolean>('open', { required: true })
const versions = useVersionStore()
const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')
const share = ref<LayoutShareStatus | IssuedLayoutShare | null>(null)
const selectedVersionId = ref('')
const expiresInDays = ref(7)
const busy = ref(false)
const error = ref('')

const serverVersions = computed(() => versions.items.filter((version) => !version.local))
const canIssue = computed(
  () => !!selectedVersionId.value && !busy.value && share.value?.state !== 'ACTIVE',
)

const formatTime = (value: string) =>
  new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium', timeStyle: 'short' }).format(
    new Date(/[zZ]|[+-]\d\d:?\d\d$/.test(value) ? value : `${value}Z`),
  )

async function load() {
  status.value = 'loading'
  error.value = ''
  try {
    await versions.load(String(projectId), true)
    share.value = await fetchLatestLayoutShare(projectId)
    selectedVersionId.value = String(share.value?.versionId ?? serverVersions.value[0]?.id ?? '')
    status.value = 'ready'
  } catch {
    status.value = 'error'
  }
}

async function issue() {
  if (!canIssue.value) return
  busy.value = true
  error.value = ''
  try {
    share.value = await issueLayoutShare(projectId, Number(selectedVersionId.value), expiresInDays.value)
  } catch {
    error.value = '공유 링크를 만들지 못했어요. 잠시 후 다시 시도해 주세요.'
  } finally {
    busy.value = false
  }
}

watch(open, (value) => value && void load(), { immediate: true })
</script>

<template>
  <UiModal v-model:open="open" title="배치도 공유" persistent>
    <div v-if="status === 'loading'" class="space-y-3" aria-label="공유 설정 불러오는 중">
      <UiSkeleton class="h-16" />
      <UiSkeleton class="h-10" />
    </div>
    <UiAlert v-else-if="status === 'error'" variant="danger">
      공유 설정을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <div v-else class="space-y-5">
      <section v-if="share" class="rounded-card border border-gray200 bg-gray100 p-4">
        <p class="font-semibold text-gray900">
          {{ share.state === 'ACTIVE' ? '공유 중' : share.state === 'EXPIRED' ? '만료됨' : '폐기됨' }}
        </p>
        <p class="mt-1 text-sm text-gray700-sub">만료 {{ formatTime(share.expiresAt) }}</p>
      </section>
      <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
      <template v-if="share?.state !== 'ACTIVE'">
        <label class="block space-y-2 text-sm font-semibold text-gray700">
          공유할 저장 버전
          <select v-model="selectedVersionId" class="input-white-base w-full" :disabled="busy">
            <option value="" disabled>버전을 선택해 주세요</option>
            <option v-for="version in serverVersions" :key="version.id" :value="version.id">
              {{ version.name || `자동 버전 · ${formatTime(version.createdAt)}` }}
            </option>
          </select>
        </label>
        <label class="block space-y-2 text-sm font-semibold text-gray700">
          링크 유효기간
          <select v-model="expiresInDays" class="input-white-base w-full" :disabled="busy">
            <option :value="1">1일</option><option :value="3">3일</option>
            <option :value="7">7일</option><option :value="14">14일</option>
            <option :value="30">30일</option>
          </select>
        </label>
        <p v-if="!serverVersions.length" class="text-sm text-gray700-sub">
          먼저 버전 기록에서 현재 배치를 저장해 주세요.
        </p>
      </template>
    </div>
    <template #actions>
      <UiButton variant="outline" @click="open = false">닫기</UiButton>
      <UiButton v-if="share?.state !== 'ACTIVE' && status === 'ready'" :disabled="!canIssue" @click="issue">
        {{ busy ? '발급 중…' : '조회 링크 발급' }}
      </UiButton>
    </template>
  </UiModal>
</template>
