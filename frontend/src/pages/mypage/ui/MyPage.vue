<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { UiAlert, UiButton, UiTextField } from '@naisa/ui'
import characterWave from '@naisa/ui/assets/character-wave.webp'

import { useAuthStore } from '@/entities/user'
import { useWorkspaceStore } from '@/entities/workspace'
import { updateProfile } from '@/features/edit-profile'
import { logout } from '@/features/logout'
import { ApiClientError } from '@/shared/api'

const router = useRouter()
const auth = useAuthStore()
const library = useWorkspaceStore()
void library.load()

const displayName = ref(auth.user?.displayName ?? '')
const saving = ref(false)
const loggingOut = ref(false)
const message = ref('')
const errorMessage = ref('')

watch(() => auth.user?.displayName, (value) => { if (!saving.value) displayName.value = value ?? '' })

async function saveProfile(): Promise<void> {
  const name = displayName.value.trim()
  errorMessage.value = ''
  message.value = ''
  if (!name || name.length > 60) {
    errorMessage.value = '표시 이름은 1~60자로 입력해 주세요.'
    return
  }
  saving.value = true
  try {
    auth.setUser(await updateProfile(name))
    message.value = '내 정보를 저장했어요.'
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 401) {
      auth.clearAuth()
      await router.replace({ name: 'login', query: { next: '/mypage' } })
      return
    }
    errorMessage.value = error instanceof ApiClientError ? error.message : '저장하지 못했어요. 다시 시도해 주세요.'
  } finally {
    saving.value = false
  }
}

async function signOut(): Promise<void> {
  errorMessage.value = ''
  loggingOut.value = true
  try {
    await logout()
    auth.clearAuth()
    await router.replace('/')
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 401) {
      auth.clearAuth()
      await router.replace('/')
      return
    }
    errorMessage.value = '로그아웃하지 못했어요. 잠시 후 다시 시도해 주세요.'
  } finally {
    loggingOut.value = false
  }
}
</script>

<template>
  <div class="mx-auto grid max-w-3xl gap-6">
    <section
      aria-labelledby="mypage-title"
      class="card-white-base flex items-center gap-8 p-8 max-sm:flex-col max-sm:text-center"
    >
      <img :src="characterWave" alt="" width="480" height="480" class="size-48 shrink-0 object-contain" />
      <div>
        <h1 id="mypage-title" class="text-black-h1">마이페이지</h1>
        <p class="mt-2 text-gray700-sub">{{ auth.user?.displayName }}님의 이사 준비 공간이에요.</p>
        <p v-if="library.status === 'ready'" class="mt-6 text-gray700-psm">
          이 브라우저에 저장한 워크스페이스 {{ library.items.length }}개
        </p>
        <div class="mt-4 flex flex-wrap gap-2">
          <RouterLink to="/work-spaces" class="btn btn-md btn-green50-secondary">워크스페이스 보기</RouterLink>
          <RouterLink to="/matches" class="btn btn-md btn-green50-secondary">업체 매칭 이력</RouterLink>
        </div>
      </div>
    </section>

    <section aria-labelledby="profile-title" class="card-white-base p-8">
      <h2 id="profile-title" class="text-black-h2">내 정보</h2>
      <form class="mt-6 grid gap-4" @submit.prevent="saveProfile">
        <UiTextField v-model="displayName" label="표시 이름" maxlength="60" autocomplete="nickname" :disabled="saving || loggingOut" hint="보관함과 공동 작업에서 표시되는 이름입니다." />
        <p class="text-gray700-sub">카카오 이메일: {{ auth.user?.email ?? '제공되지 않음' }}</p>
        <p class="text-gray500-small">가입일: {{ auth.user?.createdAt?.slice(0, 10) ?? '-' }}</p>
        <UiButton type="submit" :loading="saving" :disabled="loggingOut">변경사항 저장</UiButton>
      </form>
      <UiAlert v-if="message" variant="success" class="mt-4">{{ message }}</UiAlert>
      <UiAlert v-if="errorMessage" variant="danger" class="mt-4">{{ errorMessage }}</UiAlert>
      <UiButton variant="ghost" class="mt-6" :loading="loggingOut" :disabled="saving" @click="signOut">로그아웃</UiButton>
    </section>

    <section aria-labelledby="mibt-summary-title" class="card-white-base p-8">
      <h2 id="mibt-summary-title" class="text-black-h2">MIBT 인테리어 취향</h2>
      <template v-if="auth.user?.latestMibtResult">
        <p class="text-gray700-sub mt-3">최근 유형: <strong>{{ auth.user.latestMibtResult.type ?? '공동 대표 취향' }}</strong></p>
        <p class="text-gray500-small mt-1">완료: {{ new Date(auth.user.latestMibtResult.completedAt).toLocaleString('ko-KR') }}</p>
        <div class="mt-5 flex flex-wrap gap-3">
          <RouterLink :to="`/mibt/results/${auth.user.latestMibtResult.id}`" class="btn btn-md btn-evergreen-primary">최근 결과 보기</RouterLink>
          <RouterLink to="/mibt" class="btn btn-md btn-green50-secondary">다시 검사하기</RouterLink>
        </div>
      </template>
      <template v-else>
        <p class="text-gray700-sub mt-3">아직 완료한 검사가 없어요.</p>
        <RouterLink to="/mibt" class="btn btn-md btn-evergreen-primary mt-5">MIBT 검사 시작</RouterLink>
      </template>
    </section>
  </div>
</template>
