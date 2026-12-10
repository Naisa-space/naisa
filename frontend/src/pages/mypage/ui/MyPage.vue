<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { useAuthStore } from '@/entities/user'
import { updateProfile } from '@/features/edit-profile'
import { logout } from '@/features/logout'
import { ApiClientError } from '@/shared/api'

const router = useRouter()
const auth = useAuthStore()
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
  <div class="mypage">
    <div class="page-heading"><div><p class="eyebrow">MY SPACE</p><h1>내 공간</h1><p>나이사에서 사용할 이름을 확인하고 변경할 수 있어요.</p></div></div>
    <section class="page-card profile-card" aria-labelledby="profile-title">
      <div class="card-heading"><h2 id="profile-title">내 정보</h2><span>카카오 계정</span></div>
      <form @submit.prevent="saveProfile">
        <label for="display-name">표시 이름</label>
        <input id="display-name" v-model="displayName" type="text" maxlength="60" autocomplete="nickname" :disabled="saving || loggingOut" />
        <p class="field-help">보관함과 공동 작업에서 표시되는 이름입니다.</p>
        <div class="form-actions"><button class="primary-link action-button" type="submit" :disabled="saving || loggingOut">{{ saving ? '저장 중…' : '변경사항 저장' }}</button></div>
      </form>
      <p v-if="message" class="success-message" role="status">{{ message }}</p>
      <p v-if="errorMessage" class="error-message" role="alert">{{ errorMessage }}</p>
      <div class="account-details"><p><span>이메일</span><strong>{{ auth.user?.email ?? '제공되지 않음' }}</strong></p><p><span>가입일</span><strong>{{ auth.user?.createdAt?.slice(0, 10) ?? '-' }}</strong></p></div>
      <button class="logout-button" type="button" :disabled="saving || loggingOut" @click="signOut">{{ loggingOut ? '로그아웃 중…' : '로그아웃' }}</button>
    </section>
    <section class="page-card storage-card" aria-labelledby="storage-title"><h2 id="storage-title">보관함</h2><p>평면도 보관함은 준비 중이에요. 새 공간을 만들 수 있게 되면 이곳에서 이어서 작업할 수 있습니다.</p></section>
  </div>
</template>

<style scoped>
.mypage { width: min(100% - 40px, 960px); margin: 56px auto; display: grid; gap: 24px; }
.page-heading h1 { margin: 4px 0 8px; font-size: 28px; }
.page-heading p { margin: 0; color: var(--color-text-muted); }
.page-heading .eyebrow { color: var(--color-primary); font-size: 12px; font-weight: 700; letter-spacing: .12em; }
.profile-card, .storage-card { width: 100%; }
.card-heading { display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; }
.card-heading h2, .storage-card h2 { margin: 0; font-size: 20px; }
.card-heading span { padding: 6px 12px; border-radius: 100px; color: var(--color-primary); background: var(--color-secondary); font-size: 12px; }
label { display: block; margin-bottom: 8px; font-size: 14px; font-weight: 600; }
input { width: 100%; min-height: 44px; padding: 10px 12px; border: 1px solid var(--color-border); border-radius: 10px; color: var(--color-text); background: var(--color-surface); }
input:focus-visible { outline: 2px solid var(--color-primary); outline-offset: 2px; }
.field-help { color: var(--color-text-muted); font-size: 13px; }
.form-actions { display: flex; justify-content: flex-end; margin-top: 24px; }
.action-button { border: 0; cursor: pointer; }
.success-message { color: var(--color-primary); }
.error-message { color: var(--color-error); }
.account-details { margin-top: 28px; padding-top: 20px; border-top: 1px solid var(--color-border); }
.account-details p { display: flex; justify-content: space-between; gap: 20px; margin: 12px 0; font-size: 14px; }
.account-details span { color: var(--color-text-muted); }
.account-details strong { font-weight: 500; text-align: right; }
.logout-button { margin-top: 20px; padding: 0; border: 0; color: var(--color-text-muted); background: none; font-size: 14px; text-decoration: underline; cursor: pointer; }
.storage-card p { margin-bottom: 0; color: var(--color-text-muted); line-height: 1.6; }
button:disabled { opacity: .6; cursor: wait; }
@media (max-width: 520px) { .mypage { margin-top: 28px; } .profile-card, .storage-card { padding: 24px; } }
</style>
