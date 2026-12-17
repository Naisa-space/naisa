<script setup lang="ts">
import { UiAlert, UiButton, UiTextField } from '@naisa/ui'
import { ref, useId, watch } from 'vue'

import {
  type PartnerApplication,
  partnerErrorMessage,
  saveBusinessInfo,
  usePartnerApplicationStore,
} from '@/entities/partner'

import {
  type BusinessInfoErrors,
  type BusinessInfoForm,
  businessInfoFormOf,
  toBusinessInfo,
} from '../model/businessInfoForm'

/** 사업자 정보. 저장 중에는 다시 누를 수 없고, 실패해도 입력값은 그대로 둔다. */
const props = defineProps<{ application: PartnerApplication }>()
const store = usePartnerApplicationStore()
const form = ref<BusinessInfoForm>(businessInfoFormOf(props.application))
const errors = ref<BusinessInfoErrors>({})
const serverError = ref('')
const saved = ref(false)
const busy = ref(false)
const introductionId = useId()

watch(() => props.application.id, () => (form.value = businessInfoFormOf(props.application)))

async function save(): Promise<void> {
  if (busy.value) return
  const result = toBusinessInfo(form.value)
  saved.value = false
  serverError.value = ''
  if (result.errors) {
    errors.value = result.errors
    return
  }
  errors.value = {}
  busy.value = true
  try {
    store.apply(await saveBusinessInfo(result.info))
    saved.value = true
  } catch (error) {
    serverError.value = partnerErrorMessage(error)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="card-white-base grid gap-4 p-6" novalidate aria-labelledby="business-info-title" @submit.prevent="save">
    <h2 id="business-info-title" class="text-black-h3">사업자 정보</h2>
    <div class="grid gap-4 sm:grid-cols-2">
      <UiTextField v-model="form.name" label="업체명" maxlength="100" required :error="errors.name" />
      <UiTextField
        v-model="form.businessNumber" label="사업자등록번호" inputmode="numeric" placeholder="123-45-67890"
        maxlength="12" required :error="errors.businessNumber" hint="숫자 10자리, 하이픈은 있어도 돼요"
      />
      <UiTextField v-model="form.representativeName" label="대표자명" maxlength="50" required :error="errors.representativeName" />
      <UiTextField
        v-model="form.phone" label="업체 연락처" type="tel" inputmode="tel" placeholder="010-1234-5678"
        maxlength="20" required :error="errors.phone"
      />
    </div>
    <UiTextField v-model="form.businessAddress" label="사업장 주소" maxlength="255" required :error="errors.businessAddress" />
    <div class="flex flex-col gap-1">
      <label :for="introductionId" class="text-gray700-label">업체 소개 (선택)</label>
      <textarea :id="introductionId" v-model="form.introduction" class="input-white-base min-h-24" maxlength="1000" />
      <p v-if="errors.introduction" class="text-xs text-red600-error">{{ errors.introduction }}</p>
    </div>
    <UiAlert v-if="serverError" variant="danger">{{ serverError }}</UiAlert>
    <UiAlert v-else-if="saved" variant="success">사업자 정보를 저장했어요.</UiAlert>
    <div>
      <UiButton type="submit" :loading="busy" loading-text="저장 중…">사업자 정보 저장</UiButton>
    </div>
  </form>
</template>
