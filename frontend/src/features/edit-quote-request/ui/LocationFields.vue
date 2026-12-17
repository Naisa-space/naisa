<script setup lang="ts">
import { Search } from '@lucide/vue'
import { UiAlert, UiButton, UiTextField } from '@naisa/ui'
import { ref, useId } from 'vue'

import type { PartnerOption } from '@/entities/partner'
import type { QuoteLocation } from '@/entities/quote-request'
import { searchAddress } from '@/shared/lib/postcode'

import { regionCodeOf } from '../model/region'

/** 출발지·도착지 한 곳. 주소 검색으로 우편번호·도로명 주소·지역을 채우고 상세 주소는 직접 쓴다. */
defineProps<{ legend: string; regions: PartnerOption[] }>()
const location = defineModel<QuoteLocation>({ required: true })
const searchFailed = ref(false)
const searching = ref(false)
const regionId = useId()

async function search(): Promise<void> {
  searching.value = true
  try {
    const result = await searchAddress()
    if (result) {
      location.value = {
        ...location.value,
        postalCode: result.zonecode,
        address: result.roadAddress || result.jibunAddress,
        regionCode: regionCodeOf(result.sido) ?? location.value.regionCode,
      }
    }
  } catch {
    searchFailed.value = true
  } finally {
    searching.value = false
  }
}

const update = (patch: Partial<QuoteLocation>) => (location.value = { ...location.value, ...patch })
</script>

<template>
  <fieldset class="grid gap-3">
    <legend class="text-black-h4">{{ legend }}</legend>
    <UiAlert v-if="searchFailed" variant="warning">
      주소 검색을 불러오지 못했어요. 우편번호와 도로명 주소를 직접 입력해 주세요.
    </UiAlert>
    <div class="flex flex-wrap items-end gap-2">
      <UiTextField
        class="w-32"
        :model-value="location.postalCode ?? ''"
        :label="`${legend} 우편번호`"
        inputmode="numeric"
        maxlength="5"
        :readonly="!searchFailed"
        @update:model-value="update({ postalCode: String($event) || null })"
      />
      <UiButton variant="outline" :loading="searching" loading-text="여는 중…" @click="search">
        <Search class="size-4" aria-hidden="true" /> 주소 검색
      </UiButton>
    </div>
    <UiTextField
      :model-value="location.address ?? ''"
      :label="`${legend} 주소`"
      maxlength="255"
      :readonly="!searchFailed"
      placeholder="주소 검색으로 채워져요"
      @update:model-value="update({ address: String($event) || null })"
    />
    <UiTextField
      :model-value="location.addressDetail ?? ''"
      :label="`${legend} 상세 주소`"
      maxlength="100"
      placeholder="동·호수 (매칭 확정 전에는 업체에 보이지 않아요)"
      @update:model-value="update({ addressDetail: String($event) || null })"
    />
    <div class="flex flex-col gap-1">
      <label :for="regionId" class="text-gray700-label">{{ legend }} 지역</label>
      <select
        :id="regionId"
        class="input-white-base"
        :value="location.regionCode ?? ''"
        @change="update({ regionCode: ($event.target as HTMLSelectElement).value || null })"
      >
        <option value="">지역 선택</option>
        <option v-for="region in regions" :key="region.code" :value="region.code">{{ region.label }}</option>
      </select>
      <p class="text-gray500-small">업체 찾기에는 이 지역(시·도)만 써요.</p>
    </div>
  </fieldset>
</template>
