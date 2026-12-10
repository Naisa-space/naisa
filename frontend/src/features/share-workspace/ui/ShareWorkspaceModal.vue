<script setup lang="ts">
import { UiAlert, UiButton, UiModal, UiTextField } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import { useAuthStore } from '@/entities/user'
import { createSharedWorkspace, type SharedWorkspace, type Workspace } from '@/entities/workspace'

/** 이 브라우저의 워크스페이스를 서버에 만들어 함께 편집할 수 있게 한다. */
const { workspace } = defineProps<{ workspace: Workspace }>()
const emit = defineEmits<{ created: [shared: SharedWorkspace] }>()
const open = defineModel<boolean>('open', { required: true })

const auth = useAuthStore()
const moveDate = ref('')
const submitted = ref(false)
const status = ref<'idle' | 'busy' | 'failed'>('idle')
const loginLink = computed(() => ({
  path: '/login',
  query: { next: `/work-spaces/${workspace.id}` },
}))

/** 창을 닫거나 다시 열면 바뀐다. 취소한 요청의 응답을 가려낸다. */
let visit = 0

watch(
  open,
  (opened) => {
    visit++
    if (!opened) return
    submitted.value = false
    status.value = 'idle'
    void auth.checkAuth(true)
  },
  { immediate: true },
)

async function submit() {
  submitted.value = true
  if (!moveDate.value || status.value === 'busy') return
  status.value = 'busy'
  const current = visit
  const { id } = workspace
  const cancelled = () => current !== visit || id !== workspace.id
  try {
    const shared = await createSharedWorkspace({
      name: workspace.name,
      moveDate: moveDate.value,
      // 중간에 실패해 다시 눌러도 워크스페이스가 하나만 생긴다.
      createKey: id,
    })
    if (cancelled()) return
    emit('created', shared)
    open.value = false
  } catch {
    if (!cancelled()) status.value = 'failed'
  }
}
</script>

<template>
  <UiModal v-model:open="open" title="함께 작업하기">
    <p class="text-gray700-sub">
      지금은 이 브라우저에만 저장돼 있어요. 서버로 옮기면 다른 기기에서도 열고 같은 화면을 함께
      편집할 수 있어요.
    </p>
    <p v-if="auth.status === 'checking'" role="status" class="mt-4 text-gray700-psm">
      로그인을 확인하는 중…
    </p>
    <UiAlert v-else-if="auth.status === 'error'" variant="danger" class="mt-4">
      로그인 상태를 확인하지 못했어요. 잠시 후 다시 시도해 주세요.
      <template #action>
        <UiButton size="sm" variant="dangerline" @click="auth.checkAuth(true)">다시 시도</UiButton>
      </template>
    </UiAlert>
    <UiAlert v-else-if="auth.status !== 'authenticated'" class="mt-4">
      로그인하면 이어서 할 수 있어요.
    </UiAlert>
    <form v-else id="share-workspace" class="mt-4" novalidate @submit.prevent="submit">
      <UiTextField
        v-model="moveDate"
        type="date"
        label="이사 예정일"
        :error="submitted && !moveDate ? '이사 예정일을 골라 주세요' : undefined"
      />
      <UiAlert v-if="status === 'failed'" variant="danger" class="mt-4">
        서버로 옮기지 못했어요. 작업은 이 브라우저에 그대로 있어요.
      </UiAlert>
    </form>
    <template #actions>
      <UiButton variant="ghost" @click="open = false">취소</UiButton>
      <UiButton
        v-if="auth.status === 'authenticated'"
        type="submit"
        form="share-workspace"
        :loading="status === 'busy'"
      >
        서버로 옮기기
      </UiButton>
      <RouterLink
        v-else-if="auth.status === 'anonymous'"
        :to="loginLink"
        class="btn btn-md btn-evergreen-primary"
      >
        로그인하기
      </RouterLink>
    </template>
  </UiModal>
</template>
