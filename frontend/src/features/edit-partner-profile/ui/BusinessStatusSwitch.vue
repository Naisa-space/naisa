<script setup lang="ts">
import { UiAlert, UiSegmentedControl } from '@naisa/ui'
import { computed, ref } from 'vue'

import {
  businessStatusLabels,
  type PartnerBusinessStatus,
  type PartnerProfile,
  partnerErrorMessage,
  updateBusinessStatus,
  usePartnerProfileStore,
} from '@/entities/partner'

/** 영업 상태만 바꾼다. 가입 승인 결과와 서비스 이용 상태는 그대로다. */
const props = defineProps<{ profile: PartnerProfile }>()
const store = usePartnerProfileStore()
const busy = ref(false)
const error = ref('')
const options = (['OPEN', 'PAUSED'] as const).map((value) => ({ value, label: businessStatusLabels[value] }))

const status = computed({
  get: () => props.profile.businessStatus,
  set: (next: PartnerBusinessStatus) => void change(next),
})

async function change(next: PartnerBusinessStatus): Promise<void> {
  if (busy.value || !props.profile.editable || next === props.profile.businessStatus) return
  busy.value = true
  error.value = ''
  try {
    store.apply(await updateBusinessStatus(next))
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
    void store.load()
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section class="card-white-base grid gap-3 p-6" aria-labelledby="business-status-title">
    <div>
      <h2 id="business-status-title" class="text-black-h3">영업 상태</h2>
      <p class="mt-1 text-gray700-psm">휴업으로 바꿔도 가입 승인은 유지돼요. 이후 단계에서 휴업 중에는 견적 요청을 받지 않아요.</p>
    </div>
    <fieldset :disabled="!profile.editable || busy" :aria-busy="busy">
      <UiSegmentedControl v-model="status" label="영업 상태" :options="options" />
    </fieldset>
    <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
  </section>
</template>
