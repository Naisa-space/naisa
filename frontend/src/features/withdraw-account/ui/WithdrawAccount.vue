<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { UiAlert, UiButton, UiModal, UiTextField } from '@naisa/ui'
import { ApiClientError } from '@/shared/api'
import { withdrawAccount } from '../api/withdrawAccount'

const props = withDefaults(defineProps<{
  displayName: string
  disabled?: boolean
  submit?: (confirmation: string) => Promise<void>
}>(), { submit: withdrawAccount })
const emit = defineEmits<{ withdrawn: [] }>()
const open = ref(false)
const confirmation = ref('')
const busy = ref(false)
const error = ref('')
const expected = computed(() => `${props.displayName} 탈퇴하겠습니다.`)
const matches = computed(() => !!props.displayName && confirmation.value === expected.value)
watch(open, () => { confirmation.value = ''; error.value = '' })
watch(() => props.displayName, () => { confirmation.value = ''; error.value = '' })

async function confirm(): Promise<void> {
  if (!matches.value || busy.value) return
  busy.value = true
  error.value = ''
  try {
    await props.submit(confirmation.value)
    open.value = false
    emit('withdrawn')
  } catch (cause) {
    error.value = cause instanceof ApiClientError ? cause.message : '탈퇴하지 못했어요. 잠시 후 다시 시도해 주세요.'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="mt-6 flex justify-end">
    <UiButton variant="dangerline" :disabled="disabled || busy" @click="open = true">회원탈퇴</UiButton>
  </div>
  <UiModal v-model:open="open" title="회원탈퇴 확인" :persistent="busy">
    <form class="grid gap-4" @submit.prevent>
      <p class="text-gray700-psm">탈퇴하면 로그인과 서비스 이용이 중단됩니다. 보관 중인 작업과 거래·문의 이력은 자동 삭제하지 않습니다.</p>
      <p class="text-gray700-psm">아래 문구를 띄어쓰기와 마지막 마침표까지 정확히 입력해 주세요.</p>
      <p class="break-all font-bold text-black" data-testid="withdrawal-phrase">{{ expected }}</p>
      <UiTextField v-model="confirmation" label="탈퇴 확인 문구" autocomplete="off" :disabled="busy" :maxlength="100" />
      <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
      <div class="flex justify-end gap-2">
        <UiButton variant="outline" :disabled="busy" @click="open = false">취소</UiButton>
        <UiButton type="button" variant="danger" :disabled="!matches || busy" :loading="busy" loading-text="탈퇴 처리 중…" @click="confirm">탈퇴 확정</UiButton>
      </div>
    </form>
  </UiModal>
</template>
