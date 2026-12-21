<script setup lang="ts">
import { UiButton, UiModal } from '@naisa/ui'
import { computed } from 'vue'

import { pendingConfirm, settleConfirm } from './confirm'

/** confirmAction()이 띄운 확인창. 닫기·Esc는 취소로 본다. */
const open = computed({
  get: () => !!pendingConfirm.value,
  set: (value) => {
    if (!value) settleConfirm(false)
  },
})
</script>

<template>
  <UiModal v-model:open="open" :title="pendingConfirm?.title ?? ''">
    <p v-if="pendingConfirm?.message" class="text-gray700-psm">{{ pendingConfirm.message }}</p>
    <div class="mt-6 flex justify-end gap-2">
      <UiButton variant="ghost" @click="settleConfirm(false)">
        {{ pendingConfirm?.cancelLabel ?? '취소' }}
      </UiButton>
      <UiButton :variant="pendingConfirm?.danger ? 'danger' : 'primary'" @click="settleConfirm(true)">
        {{ pendingConfirm?.confirmLabel ?? '확인' }}
      </UiButton>
    </div>
  </UiModal>
</template>
