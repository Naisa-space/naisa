<script setup lang="ts">
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { ref, useId } from 'vue'

import { type PartnerSummary, updatePartnerServiceStatus } from '@/entities/admin'
import { partnerErrorMessage } from '@/entities/partner'

/**
 * 등록 업체 이용 정지(사유 필수)·해제. 정지하면 그 업체는 기존 로그인 토큰으로도 업체 기능을 쓸 수 없고,
 * 해제하면 바로 다시 쓸 수 있다. 가입 승인 결과와 영업 상태는 바뀌지 않는다.
 */
const props = defineProps<{ partner: PartnerSummary }>()
const emit = defineEmits<{ changed: [message: string] }>()
const open = ref(false)
const reason = ref('')
const error = ref('')
const busy = ref(false)
const reasonId = useId()
const suspending = () => props.partner.serviceStatus === 'ACTIVE'

async function confirm(): Promise<void> {
  if (busy.value) return
  const text = reason.value.trim()
  if (suspending() && (!text || text.length > 500)) {
    error.value = '정지 사유를 1~500자로 입력해 주세요.'
    return
  }
  busy.value = true
  error.value = ''
  try {
    await updatePartnerServiceStatus(props.partner.id, suspending() ? 'SUSPENDED' : 'ACTIVE', suspending() ? text : undefined)
    open.value = false
    reason.value = ''
    emit('changed', suspending() ? `‘${props.partner.name}’의 이용을 정지했어요.` : `‘${props.partner.name}’의 정지를 해제했어요.`)
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <UiButton size="sm" :variant="partner.serviceStatus === 'ACTIVE' ? 'dangerline' : 'outline'" @click="open = true">
    {{ partner.serviceStatus === 'ACTIVE' ? '이용 정지' : '정지 해제' }}
  </UiButton>
  <UiModal v-model:open="open" :title="partner.serviceStatus === 'ACTIVE' ? '업체 이용 정지' : '이용 정지 해제'" persistent>
    <template v-if="partner.serviceStatus === 'ACTIVE'">
      <p class="text-gray700-sub">‘{{ partner.name }}’의 업체 기능 이용을 정지할까요? 승인 결과는 유지돼요.</p>
      <div class="mt-4 flex flex-col gap-1">
        <label :for="reasonId" class="text-gray700-label">정지 사유</label>
        <textarea :id="reasonId" v-model="reason" class="input-white-base min-h-24" maxlength="500" />
      </div>
    </template>
    <p v-else class="text-gray700-sub">
      ‘{{ partner.name }}’의 이용 정지를 해제할까요? 정지 사유: {{ partner.serviceStatusReason }}
    </p>
    <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="busy" @click="open = false">취소</UiButton>
      <UiButton :variant="partner.serviceStatus === 'ACTIVE' ? 'danger' : 'primary'" :loading="busy" loading-text="처리 중…" @click="confirm">
        {{ partner.serviceStatus === 'ACTIVE' ? '정지하기' : '해제하기' }}
      </UiButton>
    </template>
  </UiModal>
</template>
