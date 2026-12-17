<script setup lang="ts">
import { Send } from '@lucide/vue'
import { UiButton } from '@naisa/ui'
import { ref } from 'vue'

import { partnerErrorMessage, submitApplication, usePartnerApplicationStore } from '@/entities/partner'

/** 심사 요청. 처리 중에는 다시 누를 수 없고, 서버도 이미 심사 중이면 그대로 돌려준다. */
const { disabled = false } = defineProps<{ disabled?: boolean }>()
const emit = defineEmits<{ submitted: []; failed: [message: string] }>()
const store = usePartnerApplicationStore()
const busy = ref(false)

async function submit(): Promise<void> {
  if (busy.value || disabled) return
  busy.value = true
  try {
    store.apply(await submitApplication())
    emit('submitted')
  } catch (error) {
    emit('failed', partnerErrorMessage(error))
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <UiButton size="lg" :disabled="disabled" :loading="busy" loading-text="제출하는 중…" @click="submit">
    <Send class="size-4" aria-hidden="true" />
    심사 요청하기
  </UiButton>
</template>
