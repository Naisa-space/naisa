<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { Check, Circle } from '@lucide/vue'

import { UiAlert, UiButton, UiTextField } from '@naisa/ui'

import { isValidLoginId, isValidPassword, LOGIN_ID_HINT, passwordRuleResults } from '../lib/credentialRules'
import type { SignupResult } from '../model/types'

const props = defineProps<{
  /** 가입 요청. 결과에 따라 아이디 중복 문구나 전체 오류를 보여 준다. */
  submit: (loginId: string, password: string) => Promise<SignupResult>
}>()

const form = ref<HTMLFormElement>()
const loginId = ref('')
const password = ref('')
const passwordConfirm = ref('')
const touched = ref({ loginId: false, password: false, passwordConfirm: false })
const submitted = ref(false)
const submitting = ref(false)
const takenLoginId = ref<string | null>(null)
const failed = ref(false)

const rules = computed(() => passwordRuleResults(password.value))
const metCount = computed(() => rules.value.filter((r) => r.met).length)

const showError = (field: keyof typeof touched.value) => submitted.value || touched.value[field]

const loginIdError = computed(() => {
  if (!showError('loginId')) return undefined
  if (!loginId.value) return '아이디를 입력해 주세요.'
  if (!isValidLoginId(loginId.value)) return `입력 형식이 맞지 않아요. ${LOGIN_ID_HINT}로 입력해 주세요.`
  if (takenLoginId.value === loginId.value) return '이미 사용 중인 아이디예요. 다른 아이디를 입력해 주세요.'
  return undefined
})

const passwordError = computed(() => {
  if (!showError('password')) return undefined
  if (!password.value) return '비밀번호를 입력해 주세요.'
  if (!isValidPassword(password.value)) return '비밀번호 조건을 확인해 주세요.'
  return undefined
})

const passwordConfirmError = computed(() => {
  if (!showError('passwordConfirm')) return undefined
  if (!passwordConfirm.value) return '비밀번호를 한 번 더 입력해 주세요.'
  if (passwordConfirm.value !== password.value) return '비밀번호가 일치하지 않아요. 다시 확인해 주세요.'
  return undefined
})

watch([loginId, password, passwordConfirm], () => { failed.value = false })

async function onSubmit(): Promise<void> {
  if (submitting.value) return
  submitted.value = true
  if (loginIdError.value || passwordError.value || passwordConfirmError.value) {
    await nextTick()
    form.value?.querySelector<HTMLInputElement>('[aria-invalid="true"]')?.focus()
    return
  }
  submitting.value = true
  failed.value = false
  try {
    const result = await props.submit(loginId.value, password.value)
    if (result === 'taken') {
      takenLoginId.value = loginId.value
      await nextTick()
      form.value?.querySelector<HTMLInputElement>('[aria-invalid="true"]')?.focus()
    } else if (result === 'failed') {
      failed.value = true
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <form ref="form" class="space-y-4" novalidate @submit.prevent="onSubmit">
    <UiTextField
      v-model.trim="loginId"
      label="아이디"
      placeholder="아이디를 입력해 주세요"
      autocomplete="username"
      maxlength="20"
      :error="loginIdError"
      :hint="LOGIN_ID_HINT"
      @blur="touched.loginId = true"
    />
    <div class="space-y-2">
      <UiTextField
        v-model="password"
        label="비밀번호"
        placeholder="비밀번호를 입력해 주세요"
        type="password"
        autocomplete="new-password"
        maxlength="64"
        :error="passwordError"
        @blur="touched.password = true"
      />
      <ul aria-label="비밀번호 조건" class="grid grid-cols-2 gap-x-4 gap-y-1 sm:grid-cols-3">
        <li
          v-for="{ rule, met } in rules"
          :key="rule.id"
          class="flex items-center gap-1 text-xs"
          :class="met ? 'text-mint700-success' : 'text-gray500-small'"
          :data-met="met"
        >
          <Check v-if="met" class="size-3.5 shrink-0" aria-hidden="true" />
          <Circle v-else class="size-3.5 shrink-0" aria-hidden="true" />
          <span>{{ rule.label }}</span>
          <span class="sr-only">{{ met ? '충족' : '미충족' }}</span>
        </li>
      </ul>
      <p class="sr-only" aria-live="polite">비밀번호 조건 {{ rules.length }}개 중 {{ metCount }}개 충족</p>
    </div>
    <UiTextField
      v-model="passwordConfirm"
      label="비밀번호 확인"
      placeholder="비밀번호를 한 번 더 입력해 주세요"
      type="password"
      autocomplete="new-password"
      maxlength="64"
      :error="passwordConfirmError"
      @blur="touched.passwordConfirm = true"
    />
    <UiAlert v-if="failed" variant="danger">회원가입하지 못했어요. 잠시 후 다시 시도해 주세요.</UiAlert>
    <UiButton type="submit" size="lg" class="w-full" :loading="submitting" loading-text="가입하는 중…">회원가입</UiButton>
  </form>
</template>
