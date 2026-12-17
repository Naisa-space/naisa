<script setup lang="ts">
import { UiAlert, UiButton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import {
  type PartnerOptions,
  type PartnerProfile,
  partnerErrorMessage,
  updatePartnerServices,
  usePartnerProfileStore,
} from '@/entities/partner'

import { isDirty } from '../model/selection'
import OptionChecklist from './OptionChecklist.vue'

/** 제공 이사 유형과 부가 서비스. 두 목록을 한 번에 저장한다. */
const props = defineProps<{ profile: PartnerProfile; options: PartnerOptions }>()
const store = usePartnerProfileStore()
const moveTypes = ref<string[]>([...props.profile.moveTypes])
const serviceOptions = ref<string[]>([...props.profile.serviceOptions])
const busy = ref(false)
const error = ref('')
const saved = ref(false)
const dirty = computed(() =>
  isDirty(moveTypes.value, props.profile.moveTypes) || isDirty(serviceOptions.value, props.profile.serviceOptions))

watch(() => props.profile.updatedAt, () => {
  moveTypes.value = [...props.profile.moveTypes]
  serviceOptions.value = [...props.profile.serviceOptions]
})

async function save(): Promise<void> {
  if (busy.value || !dirty.value) return
  busy.value = true
  error.value = ''
  saved.value = false
  try {
    store.apply(await updatePartnerServices(moveTypes.value, serviceOptions.value))
    saved.value = true
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section class="card-white-base grid gap-4 p-6" aria-labelledby="service-types-title">
    <div>
      <h2 id="service-types-title" class="text-black-h3">이사 유형·부가 서비스</h2>
      <p class="mt-1 text-gray700-psm">고객이 견적을 요청할 때 맞는 업체를 찾는 데 쓰여요.</p>
    </div>
    <OptionChecklist v-model="moveTypes" legend="이사 유형" :options="options.moveTypes" :disabled="!profile.editable || busy" />
    <OptionChecklist
      v-model="serviceOptions" legend="부가 서비스" :options="options.serviceOptions" :disabled="!profile.editable || busy"
    />
    <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
    <UiAlert v-else-if="saved && !dirty" variant="success">이사 유형과 부가 서비스를 저장했어요.</UiAlert>
    <div class="flex items-center gap-3">
      <UiButton :disabled="!profile.editable || !dirty" :loading="busy" loading-text="저장 중…" @click="save">서비스 저장</UiButton>
      <span v-if="dirty" class="text-gray500-small">저장하지 않은 변경이 있어요</span>
    </div>
  </section>
</template>
