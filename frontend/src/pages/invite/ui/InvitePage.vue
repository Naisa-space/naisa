<script setup lang="ts">
import { UiAlert, UiButton, UiTextField } from '@naisa/ui'
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { fetchInvite, type InvitePreview, joinInvite, ROLE_LABEL } from '@/entities/workspace'
import { ApiClientError } from '@/shared/api'

/** 협업자 초대 링크로 들어온 화면. 로그인은 라우터가 먼저 확인한다. */
const { code } = defineProps<{ code: string }>()
const router = useRouter()

const invite = ref<InvitePreview>()
const state = ref<'loading' | 'ready' | 'missing' | 'failed'>('loading')
const password = ref('')
const error = ref('')
const joining = ref(false)

let visit = 0
watch(() => code, load, { immediate: true })

async function load() {
  const current = ++visit
  state.value = 'loading'
  error.value = ''
  try {
    const found = await fetchInvite(code)
    if (current !== visit) return
    // 이미 참여한 사람은 바로 들어간다.
    if (found.joinedRole) return enter(found.projectId)
    invite.value = found
    state.value = 'ready'
  } catch (caught) {
    if (current !== visit) return
    state.value = caught instanceof ApiClientError && caught.status === 404 ? 'missing' : 'failed'
  }
}

async function join() {
  if (joining.value || !invite.value) return
  if (invite.value.passwordRequired && !/^\d{4}$/.test(password.value)) {
    error.value = '숫자 4자리를 입력해 주세요.'
    return
  }
  joining.value = true
  error.value = ''
  try {
    const result = await joinInvite(
      code,
      invite.value.passwordRequired ? password.value : undefined,
    )
    await enter(result.projectId)
  } catch (caught) {
    if (caught instanceof ApiClientError && caught.status === 404) {
      state.value = 'missing'
      return
    }
    error.value =
      caught instanceof ApiClientError && caught.status !== undefined && caught.status < 500
        ? caught.message
        : '참여하지 못했어요. 잠시 후 다시 시도해 주세요.'
    if (caught instanceof ApiClientError && caught.status === 403) password.value = ''
  } finally {
    joining.value = false
  }
}

function enter(projectId: number) {
  return router.replace(`/work-spaces/${projectId}`)
}
</script>

<template>
  <section class="card-white-base mx-auto max-w-xl p-8 max-sm:p-6" aria-labelledby="invite-title">
    <p class="text-evergreen-a">함께 작업 초대</p>
    <template v-if="state === 'loading'">
      <h1 id="invite-title" class="mt-2 text-black-h1">초대를 확인하는 중…</h1>
    </template>
    <template v-else-if="state === 'missing'">
      <h1 id="invite-title" class="mt-2 text-black-h1">초대 링크를 찾을 수 없어요</h1>
      <p class="mt-3 text-gray700-sub">
        링크가 바뀌었거나 꺼졌을 수 있어요. 초대한 사람에게 새 링크를 받아 주세요.
      </p>
      <RouterLink to="/work-spaces" class="btn btn-md btn-evergreen-primary mt-8">
        작업 목록으로
      </RouterLink>
    </template>
    <template v-else-if="state === 'failed'">
      <h1 id="invite-title" class="mt-2 text-black-h1">초대를 확인하지 못했어요</h1>
      <p class="mt-3 text-gray700-sub">잠시 후 다시 시도해 주세요.</p>
      <UiButton class="mt-8" @click="load">다시 시도</UiButton>
    </template>
    <template v-else-if="invite">
      <h1 id="invite-title" class="mt-2 text-black-h1">
        {{ invite.ownerDisplayName }} 님이
        {{ invite.name ? `‘${invite.name}’에` : '워크스페이스에' }} 초대했어요
      </h1>
      <p class="mt-3 text-gray700-sub">
        참여하면 <strong>{{ ROLE_LABEL[invite.role] }}</strong> 권한으로 함께 작업해요.
        <template v-if="invite.passwordRequired">
          비밀번호를 걸어 둔 워크스페이스라 초대한 사람에게 받은 4자리 비밀번호를 입력해 주세요.
        </template>
      </p>
      <form class="mt-8 grid gap-5" novalidate @submit.prevent="join">
        <UiTextField
          v-if="invite.passwordRequired"
          v-model="password"
          label="비밀번호"
          inputmode="numeric"
          autocomplete="off"
          maxlength="4"
          autofocus
          :disabled="joining"
          @input="error = ''"
        />
        <UiAlert v-if="error" variant="danger" role="alert">{{ error }}</UiAlert>
        <UiButton
          type="submit"
          size="lg"
          class="w-full"
          :loading="joining"
          loading-text="참여하는 중…"
        >
          참여하기
        </UiButton>
      </form>
    </template>
  </section>
</template>
