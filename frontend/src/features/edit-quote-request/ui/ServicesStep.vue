<script setup lang="ts">
import { UiAlert } from '@naisa/ui'
import { onMounted, ref, useId } from 'vue'

import { fetchPartnerOptions, type PartnerOptions } from '@/entities/partner'

import type { QuoteForm } from '../model/quoteForm'

/** 4단계: 이사 유형 하나와 부가 서비스. 선택지는 업체 설정과 같은 서버 목록이다. */
const form = defineModel<QuoteForm>({ required: true })
const options = ref<PartnerOptions | null>(null)
const failed = ref(false)
const memoId = useId()
onMounted(async () => {
  try {
    options.value = await fetchPartnerOptions()
  } catch {
    failed.value = true
  }
})

function toggle(code: string): void {
  const selected = form.value.serviceOptions
  form.value.serviceOptions = selected.includes(code) ? selected.filter((item) => item !== code) : [...selected, code]
}
</script>

<template>
  <div class="grid gap-6">
    <UiAlert v-if="failed" variant="danger">선택지를 불러오지 못했어요. 새로고침해 주세요.</UiAlert>
    <template v-if="options">
      <fieldset>
        <legend class="text-gray700-label">이사 유형</legend>
        <div class="mt-2 flex flex-wrap gap-2">
          <label v-for="type in options.moveTypes" :key="type.code"
            class="flex cursor-pointer items-center gap-2 rounded-input border border-gray200 px-3 py-2 text-sm has-checked:border-evergreen has-checked:bg-green50">
            <input v-model="form.moveType" type="radio" name="move-type" :value="type.code" class="accent-evergreen" />
            {{ type.label }}
          </label>
        </div>
      </fieldset>
      <fieldset>
        <legend class="text-gray700-label">부가 서비스 (선택)</legend>
        <div class="mt-2 flex flex-wrap gap-2">
          <label v-for="option in options.serviceOptions" :key="option.code"
            class="flex cursor-pointer items-center gap-2 rounded-input border border-gray200 px-3 py-2 text-sm has-checked:border-evergreen has-checked:bg-green50">
            <input type="checkbox" class="accent-evergreen" :checked="form.serviceOptions.includes(option.code)"
              @change="toggle(option.code)" />
            {{ option.label }}
          </label>
        </div>
      </fieldset>
    </template>
    <div class="flex flex-col gap-1">
      <label :for="memoId" class="text-gray700-label">요청 사항 (선택)</label>
      <textarea :id="memoId" v-model="form.memo" class="input-white-base min-h-24" maxlength="1000"
        placeholder="업체가 미리 알아야 할 점을 입력해 주세요" />
    </div>
  </div>
</template>
