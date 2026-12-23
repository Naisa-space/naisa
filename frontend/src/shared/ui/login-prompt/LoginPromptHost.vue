<script setup lang="ts">
import { LogIn } from '@lucide/vue'
import { UiButton, UiModal } from '@naisa/ui'
import { computed } from 'vue'
import { useRouter } from 'vue-router'

import { closeLoginPrompt, loginPrompt } from './loginPrompt'

/** requestLogin()이 띄운 로그인 안내. 닫기·Esc·바깥 누르기는 지금 화면에 머문다. */
const router = useRouter()
const open = computed({
  get: () => !!loginPrompt.value,
  set: (value) => {
    if (!value) closeLoginPrompt()
  },
})
const message = computed(() =>
  loginPrompt.value?.reason === 'error'
    ? '로그인 상태를 확인하지 못했어요. 로그인 화면에서 다시 시도해 주세요.'
    : '해당 기능을 이용하려면 로그인을 진행해 주세요.',
)

async function goToLogin() {
  const next = loginPrompt.value?.next
  closeLoginPrompt()
  await router.push({ name: 'login', query: next ? { next } : {} })
}
</script>

<template>
  <UiModal v-model:open="open" title="로그인이 필요해요">
    <p class="text-gray700-psm">{{ message }}</p>
    <div class="mt-6 flex justify-end gap-2">
      <UiButton variant="ghost" @click="closeLoginPrompt()">나중에 할게요</UiButton>
      <UiButton variant="primary" @click="goToLogin">
        <LogIn class="size-4" aria-hidden="true" />
        로그인 하러 가기
      </UiButton>
    </div>
  </UiModal>
</template>
