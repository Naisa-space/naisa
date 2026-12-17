<script setup lang="ts">
import { UiAlert, UiButton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import {
  type PartnerOption,
  type PartnerProfile,
  partnerErrorMessage,
  updatePartnerRegions,
  usePartnerProfileStore,
} from '@/entities/partner'

import { isDirty } from '../model/selection'
import OptionChecklist from './OptionChecklist.vue'

/** 서비스 가능 지역(시·도). 저장한 값은 서버 프로필에서 다시 읽어 새로고침 후에도 같다. */
const props = defineProps<{ profile: PartnerProfile; regions: PartnerOption[] }>()
const store = usePartnerProfileStore()
const selected = ref<string[]>([...props.profile.regions])
const busy = ref(false)
const error = ref('')
const saved = ref(false)
const dirty = computed(() => isDirty(selected.value, props.profile.regions))

watch(() => props.profile.regions, (regions) => (selected.value = [...regions]))

async function save(): Promise<void> {
  if (busy.value || !dirty.value) return
  busy.value = true
  error.value = ''
  saved.value = false
  try {
    store.apply(await updatePartnerRegions(selected.value))
    saved.value = true
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <section class="card-white-base grid gap-4 p-6" aria-labelledby="regions-title">
    <div>
      <h2 id="regions-title" class="text-black-h3">서비스 가능 지역</h2>
      <p class="mt-1 text-gray700-psm">이사를 맡을 수 있는 시·도를 모두 골라 주세요.</p>
    </div>
    <OptionChecklist v-model="selected" legend="시·도" :options="regions" :disabled="!profile.editable || busy" />
    <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
    <UiAlert v-else-if="saved && !dirty" variant="success">서비스 지역 {{ profile.regions.length }}곳을 저장했어요.</UiAlert>
    <div class="flex items-center gap-3">
      <UiButton :disabled="!profile.editable || !dirty" :loading="busy" loading-text="저장 중…" @click="save">지역 저장</UiButton>
      <span v-if="dirty" class="text-gray500-small">저장하지 않은 변경이 있어요</span>
    </div>
  </section>
</template>
