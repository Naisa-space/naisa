<script setup lang="ts">
import { UiSkeleton } from '@naisa/ui'
import { computed } from 'vue'

import { usePartnerProfileStore } from '@/entities/partner'
import { ServiceRegionsForm, ServiceTypesForm } from '@/features/edit-partner-offerings'

const store = usePartnerProfileStore()
const profile = computed(() => store.profile)
const options = computed(() => store.options)
</script>

<template>
  <section aria-labelledby="partner-settings-title">
    <h1 id="partner-settings-title" class="text-black-h1">서비스 설정</h1>
    <p class="mt-2 text-gray700-sub">서비스 가능 지역과 제공하는 이사 유형을 정해 주세요.</p>
    <UiSkeleton v-if="!profile || !options" class="mt-6 h-64" />
    <div v-else class="mt-6 grid gap-4">
      <ServiceRegionsForm :profile="profile" :regions="options.regions" />
      <ServiceTypesForm :profile="profile" :options="options" />
    </div>
  </section>
</template>
