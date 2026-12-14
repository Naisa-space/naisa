<script setup lang="ts">
import { UiAlert, UiButton, UiModal, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import {
  fetchLatestLayoutShare,
  issueLayoutShare,
  reissueLayoutShare,
  revokeLayoutShare,
  type IssuedLayoutShare,
  type LayoutShareStatus,
} from '@/entities/layout-share'
import { useVersionStore } from '@/entities/workspace'
import { ApiClientError } from '@/shared/api'

const { projectId } = defineProps<{ projectId: number }>()
const open = defineModel<boolean>('open', { required: true })
const versions = useVersionStore()
const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')
const share = ref<LayoutShareStatus | IssuedLayoutShare | null>(null)
const selectedVersionId = ref('')
const expiresInDays = ref(7)
const busy = ref(false)
const error = ref('')
const notice = ref('')
let requestGeneration = 0

const serverVersions = computed(() => versions.items.filter((version) => !version.local))
const activeShare = computed(() => share.value?.state === 'ACTIVE')
const canIssue = computed(
  () => status.value === 'ready' && !!selectedVersionId.value && !busy.value && !activeShare.value,
)

const formatTime = (value: string) =>
  new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium', timeStyle: 'short' }).format(
    new Date(/[zZ]|[+-]\d\d:?\d\d$/.test(value) ? value : `${value}Z`),
  )

async function load() {
  const generation = ++requestGeneration
  status.value = 'loading'
  busy.value = false
  share.value = null
  error.value = ''
  notice.value = ''
  try {
    await versions.load(String(projectId))
    if (generation !== requestGeneration || !open.value) return
    if (versions.status === 'error') {
      status.value = 'error'
      return
    }
    const latest = await fetchLatestLayoutShare(projectId)
    if (generation !== requestGeneration || !open.value) return
    share.value = latest
    selectedVersionId.value = String(
      latest?.state === 'ACTIVE' ? latest.versionId : (serverVersions.value[0]?.id ?? ''),
    )
    status.value = 'ready'
  } catch {
    if (generation === requestGeneration && open.value) status.value = 'error'
  }
}

function beginMutation() {
  const generation = ++requestGeneration
  busy.value = true
  error.value = ''
  notice.value = ''
  return generation
}

const isCurrent = (generation: number) => generation === requestGeneration && open.value

async function recoverLatest(generation: number, fallbackMessage: string) {
  try {
    const latest = await fetchLatestLayoutShare(projectId)
    if (!isCurrent(generation)) return
    share.value = latest
    error.value = latest?.state === 'ACTIVE'
      ? '요청 결과가 불명확해 최신 상태를 확인했어요. 활성 링크 주소가 필요하면 폐기 후 재발급해 주세요.'
      : '요청 결과가 불명확해 최신 공유 상태를 다시 확인했어요.'
  } catch {
    if (isCurrent(generation)) error.value = fallbackMessage
  }
}

const isUncertain = (cause: unknown) =>
  !(cause instanceof ApiClientError) ||
  cause.status === undefined ||
  cause.status >= 500 ||
  cause.code === 'NETWORK_ERROR' ||
  cause.code === 'NETWORK_TIMEOUT'

async function issue() {
  if (!canIssue.value) return
  const generation = beginMutation()
  try {
    const issued = await issueLayoutShare(projectId, Number(selectedVersionId.value), expiresInDays.value)
    if (!isCurrent(generation)) return
    share.value = issued
    notice.value = '새 링크를 만들었어요. 이 창을 닫기 전에 복사해 주세요.'
  } catch (cause) {
    if (!isCurrent(generation)) return
    if (isUncertain(cause)) {
      await recoverLatest(generation, '공유 링크 발급 결과를 확인하지 못했어요. 다시 열어 상태를 확인해 주세요.')
    } else error.value = '공유 링크를 만들지 못했어요. 입력과 권한을 확인해 주세요.'
  } finally {
    if (isCurrent(generation)) busy.value = false
  }
}

async function copyLink() {
  if (!share.value || !('url' in share.value)) return
  try {
    await navigator.clipboard.writeText(share.value.url)
    notice.value = '공유 링크를 복사했어요.'
  } catch {
    error.value = '링크를 복사하지 못했어요. 브라우저의 클립보드 권한을 확인해 주세요.'
  }
}

async function revoke() {
  if (status.value !== 'ready' || !activeShare.value || !share.value || busy.value ||
    !window.confirm('이 링크를 폐기할까요? 받은 사람은 더 이상 열 수 없어요.')) return
  const generation = beginMutation()
  try {
    await revokeLayoutShare(projectId, share.value.id)
    if (!isCurrent(generation)) return
    share.value = { ...share.value, state: 'REVOKED' }
    notice.value = '공유 링크를 폐기했어요.'
  } catch (cause) {
    if (!isCurrent(generation)) return
    if (isUncertain(cause)) {
      await recoverLatest(generation, '공유 링크 폐기 결과를 확인하지 못했어요. 다시 열어 상태를 확인해 주세요.')
    } else error.value = '공유 링크를 폐기하지 못했어요.'
  } finally {
    if (isCurrent(generation)) busy.value = false
  }
}

async function reissue() {
  if (status.value !== 'ready' || !share.value || busy.value) return
  const generation = beginMutation()
  try {
    const issued = await reissueLayoutShare(projectId, share.value.id, expiresInDays.value)
    if (!isCurrent(generation)) return
    share.value = issued
    notice.value = '이전 링크를 닫고 새 링크를 만들었어요. 지금 복사해 주세요.'
  } catch (cause) {
    if (!isCurrent(generation)) return
    if (isUncertain(cause)) {
      await recoverLatest(generation, '공유 링크 재발급 결과를 확인하지 못했어요. 다시 열어 상태를 확인해 주세요.')
    } else error.value = '공유 링크를 재발급하지 못했어요.'
  } finally {
    if (isCurrent(generation)) busy.value = false
  }
}

watch(
  [open, () => projectId],
  ([isOpen]) => {
    if (isOpen) void load()
    else {
      requestGeneration++
      busy.value = false
      share.value = null
      status.value = 'idle'
      error.value = ''
      notice.value = ''
    }
  },
  { immediate: true },
)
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
      <UiAlert v-if="notice" variant="success">{{ notice }}</UiAlert>
      <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
      <div v-if="share && 'url' in share" class="space-y-2">
        <label for="issued-share-url" class="text-sm font-semibold text-gray700">이번에 발급한 링크</label>
        <div class="flex gap-2">
          <input id="issued-share-url" :value="share.url" readonly class="input-white-base min-w-0 flex-1" />
          <UiButton variant="outline" @click="copyLink">복사</UiButton>
        </div>
      </div>
      <UiAlert v-else-if="share?.state === 'ACTIVE'" variant="info">
        보안을 위해 기존 링크 주소는 다시 표시하지 않아요. 주소가 필요하면 재발급해 주세요.
      </UiAlert>
      <template v-if="!activeShare">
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
      <label v-if="share" class="block space-y-2 text-sm font-semibold text-gray700">
        재발급 링크 유효기간
        <select v-model="expiresInDays" class="input-white-base w-full" :disabled="busy">
          <option :value="1">1일</option><option :value="3">3일</option>
          <option :value="7">7일</option><option :value="14">14일</option>
          <option :value="30">30일</option>
        </select>
      </label>
    </div>
    <template #actions>
      <UiButton variant="outline" @click="open = false">닫기</UiButton>
      <UiButton v-if="!activeShare && status === 'ready'" :disabled="!canIssue" @click="issue">
        {{ busy ? '발급 중…' : '조회 링크 발급' }}
      </UiButton>
      <UiButton
        v-if="activeShare && status === 'ready'"
        variant="dangerline"
        :disabled="busy"
        @click="revoke"
      >
        폐기
      </UiButton>
      <UiButton v-if="share && status === 'ready'" :disabled="busy" @click="reissue">
        {{ busy ? '처리 중…' : '재발급' }}
      </UiButton>
    </template>
  </UiModal>
</template>
