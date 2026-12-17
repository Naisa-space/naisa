<script setup lang="ts">
import { UiAlert, UiButton, UiTextField } from '@naisa/ui'
import { ref, useId, watch } from 'vue'

import {
  formatBusinessNumber,
  type PartnerProfile,
  partnerErrorMessage,
  updatePartnerProfile,
  usePartnerProfileStore,
} from '@/entities/partner'

import { type ProfileErrors, type ProfileForm, profileFormOf, toProfileInput } from '../model/profileForm'

const props = defineProps<{ profile: PartnerProfile }>()
const store = usePartnerProfileStore()
const form = ref<ProfileForm>(profileFormOf(props.profile))
const errors = ref<ProfileErrors>({})
const serverError = ref('')
const saved = ref(false)
const busy = ref(false)
const introductionId = useId()

watch(() => props.profile.updatedAt, () => (form.value = profileFormOf(props.profile)))

async function save(): Promise<void> {
  if (busy.value || !props.profile.editable) return
  const result = toProfileInput(form.value)
  saved.value = false
  serverError.value = ''
  if (result.errors) {
    errors.value = result.errors
    return
  }
  errors.value = {}
  busy.value = true
  try {
    store.apply(await updatePartnerProfile(result.input))
    saved.value = true
  } catch (error) {
    serverError.value = partnerErrorMessage(error)
    void store.load()
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="card-white-base grid gap-4 p-6" novalidate aria-labelledby="profile-form-title" @submit.prevent="save">
    <h2 id="profile-form-title" class="text-black-h3">업체 정보</h2>
    <fieldset class="grid gap-4" :disabled="!profile.editable">
      <div class="grid gap-4 sm:grid-cols-2">
        <UiTextField v-model="form.name" label="업체명" maxlength="100" required :error="errors.name" />
        <UiTextField
          :model-value="formatBusinessNumber(profile.businessNumber)" label="사업자등록번호" readonly
          hint="승인 후에는 바꿀 수 없어요"
        />
        <UiTextField v-model="form.representativeName" label="대표자명" maxlength="50" required :error="errors.representativeName" />
        <UiTextField v-model="form.phone" label="업체 연락처" type="tel" maxlength="20" required :error="errors.phone" />
      </div>
      <UiTextField v-model="form.businessAddress" label="사업장 주소" maxlength="255" required :error="errors.businessAddress" />
      <div class="flex flex-col gap-1">
        <label :for="introductionId" class="text-gray700-label">업체 소개</label>
        <textarea :id="introductionId" v-model="form.introduction" class="input-white-base min-h-28" maxlength="1000" />
        <p v-if="errors.introduction" class="text-xs text-red600-error">{{ errors.introduction }}</p>
      </div>
    </fieldset>
    <UiAlert v-if="serverError" variant="danger">{{ serverError }}</UiAlert>
    <UiAlert v-else-if="saved" variant="success">업체 정보를 저장했어요.</UiAlert>
    <div>
      <UiButton type="submit" :disabled="!profile.editable" :loading="busy" loading-text="저장 중…">저장하기</UiButton>
    </div>
  </form>
</template>
