<script setup lang="ts">
import { Check, X } from '@lucide/vue'
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { ref, useId } from 'vue'

import { approveApplication, rejectApplication } from '@/entities/admin'
import { partnerErrorMessage } from '@/entities/partner'

/**
 * 승인 대기 신청의 승인·반려. 확인을 거친 뒤 보내고, 처리 중에는 다시 누를 수 없다.
 * 서버가 다른 결과로 이미 처리했으면(409) 알리고 상세를 다시 읽게 한다.
 */
const props = defineProps<{ companyId: number; companyName: string }>()
const emit = defineEmits<{ changed: [message: string] }>()
const approving = ref(false)
const rejecting = ref(false)
const reason = ref('')
const reasonError = ref('')
const error = ref('')
const busy = ref(false)
const reasonId = useId()

async function approve(): Promise<void> {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await approveApplication(props.companyId)
    approving.value = false
    emit('changed', `‘${props.companyName}’을(를) 승인했어요. 신청 회원에게 업체 권한이 생겼어요.`)
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
    emit('changed', '')
  } finally {
    busy.value = false
  }
}

async function reject(): Promise<void> {
  if (busy.value) return
  const text = reason.value.trim()
  if (!text || text.length > 500) {
    reasonError.value = '반려 사유를 1~500자로 입력해 주세요. 신청자에게 그대로 보여요.'
    return
  }
  busy.value = true
  reasonError.value = ''
  error.value = ''
  try {
    await rejectApplication(props.companyId, text)
    rejecting.value = false
    reason.value = ''
    emit('changed', `‘${props.companyName}’ 신청을 반려했어요.`)
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
    emit('changed', '')
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="mt-4 flex flex-wrap gap-2">
    <UiButton @click="approving = true"><Check class="size-4" aria-hidden="true" />승인</UiButton>
    <UiButton variant="dangerline" @click="rejecting = true"><X class="size-4" aria-hidden="true" />반려</UiButton>
    <UiAlert v-if="error && !approving && !rejecting" variant="danger" class="w-full">{{ error }}</UiAlert>

    <UiModal v-model:open="approving" title="가입 승인">
      <p class="text-gray700-sub">‘{{ companyName }}’을(를) 승인할까요? 신청 회원에게 업체(PARTNER) 권한이 생겨요.</p>
      <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
      <template #actions>
        <UiButton variant="ghost" :disabled="busy" @click="approving = false">취소</UiButton>
        <UiButton :loading="busy" loading-text="승인 중…" @click="approve">승인하기</UiButton>
      </template>
    </UiModal>

    <UiModal v-model:open="rejecting" title="가입 반려" persistent>
      <div class="flex flex-col gap-1">
        <label :for="reasonId" class="text-gray700-label">반려 사유</label>
        <textarea :id="reasonId" v-model="reason" class="input-white-base min-h-28" maxlength="500"
          placeholder="예: 사업자등록증이 흐려 확인할 수 없어요. 선명한 파일로 다시 올려 주세요." />
        <p v-if="reasonError" class="text-xs text-red600-error">{{ reasonError }}</p>
        <p v-else class="text-gray500-small">신청자가 이 사유를 보고 정보를 보완해 다시 제출할 수 있어요.</p>
      </div>
      <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
      <template #actions>
        <UiButton variant="ghost" :disabled="busy" @click="rejecting = false">취소</UiButton>
        <UiButton variant="danger" :loading="busy" loading-text="반려 중…" @click="reject">반려하기</UiButton>
      </template>
    </UiModal>
  </div>
</template>
