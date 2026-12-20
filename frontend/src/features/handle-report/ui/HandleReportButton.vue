<script setup lang="ts">
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { ref, useId } from 'vue'

import { ADMIN_REASON_MAX, type AdminReportDetail, handleReport, type ReportResult, reportStatusLabels } from '@/entities/admin'

import { type AdminActionLock, useAdminAction } from '../model/useAdminAction'

/** 신고 처리. 결과와 사유는 처리 이력에 남고 다시 바꿀 수 없다. */
const props = defineProps<{ reportId: number; lock: AdminActionLock }>()
const emit = defineEmits<{ handled: [report: AdminReportDetail]; stale: [message: string] }>()
const result = ref<ReportResult>('RESOLVED')
const reasonId = useId()
const choices: { value: ReportResult; hint: string }[] = [
  { value: 'RESOLVED', hint: '리뷰 숨김·이용 정지 같은 조치를 했거나 주의를 줬어요.' },
  { value: 'DISMISSED', hint: '확인했지만 문제가 없어요.' },
]
const { open, reason, error, start, submit } = useAdminAction(
  props.lock,
  (text) => handleReport(props.reportId, result.value, text),
  (report) => emit('handled', report),
  (message) => emit('stale', message),
)
</script>

<template>
  <UiButton :disabled="lock.busy" @click="start">신고 처리하기</UiButton>
  <UiModal v-model:open="open" title="신고 처리" persistent>
    <fieldset class="grid gap-2" :disabled="lock.busy">
      <legend class="mb-1 text-gray700-label">처리 결과</legend>
      <label v-for="choice in choices" :key="choice.value" class="flex items-start gap-2 text-black-psm">
        <input v-model="result" type="radio" name="report-result" :value="choice.value" class="mt-1 accent-evergreen" />
        <span>{{ reportStatusLabels[choice.value] }}<span class="block text-gray500-small">{{ choice.hint }}</span></span>
      </label>
    </fieldset>
    <div class="mt-4 flex flex-col gap-1">
      <label :for="reasonId" class="text-gray700-label">처리 사유</label>
      <textarea :id="reasonId" v-model="reason" class="input-white-base min-h-24" :maxlength="ADMIN_REASON_MAX" :disabled="lock.busy" />
      <p class="text-gray500-small">처리 이력에 남고, 처리한 뒤에는 결과를 바꿀 수 없어요. 처리만으로 리뷰나 업체 상태가 바뀌지는 않아요.</p>
    </div>
    <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="lock.busy" @click="open = false">취소</UiButton>
      <UiButton :loading="lock.busy" loading-text="처리 중…" @click="submit">처리하기</UiButton>
    </template>
  </UiModal>
</template>
