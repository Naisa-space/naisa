<script setup lang="ts">
import { UiAlert, UiButton, UiTextField } from '@naisa/ui'
import { ref } from 'vue'

import { partnerErrorMessage, startApplication, usePartnerApplicationStore } from '@/entities/partner'

/** 업체명으로 신청을 시작한다. 이미 신청이 있으면 서버가 기존 신청을 돌려주므로 여러 번 눌러도 하나다. */
const store = usePartnerApplicationStore()
const name = ref('')
const fieldError = ref('')
const serverError = ref('')
const busy = ref(false)

async function start(): Promise<void> {
  if (busy.value) return
  const companyName = name.value.trim()
  if (!companyName || companyName.length > 100) {
    fieldError.value = '업체명을 1~100자로 입력해 주세요.'
    return
  }
  busy.value = true
  fieldError.value = ''
  serverError.value = ''
  try {
    store.apply(await startApplication(companyName))
  } catch (cause) {
    serverError.value = partnerErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="card-white-base grid gap-4 p-6" novalidate @submit.prevent="start">
    <div>
      <h2 class="text-black-h3">신청 시작</h2>
      <p class="mt-1 text-gray700-psm">업체명을 입력하면 신청서가 만들어지고, 나중에 이어서 작성할 수 있어요.</p>
    </div>
    <UiTextField v-model="name" label="업체명" maxlength="100" required :error="fieldError || undefined" />
    <div>
      <UiButton type="submit" :loading="busy" loading-text="만드는 중…">신청 시작하기</UiButton>
    </div>
    <UiAlert v-if="serverError" variant="danger">{{ serverError }}</UiAlert>
  </form>
</template>
