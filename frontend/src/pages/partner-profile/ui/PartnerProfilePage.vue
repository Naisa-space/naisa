<script setup lang="ts">
import { UiSkeleton } from '@naisa/ui'
import { computed } from 'vue'

import { usePartnerProfileStore } from '@/entities/partner'
import { BusinessStatusSwitch, PartnerProfileForm } from '@/features/edit-partner-profile'

const store = usePartnerProfileStore()
const profile = computed(() => store.profile)
</script>

<template>
  <section aria-labelledby="partner-profile-title">
    <h1 id="partner-profile-title" class="text-black-h1">업체 프로필</h1>
    <p class="mt-2 text-gray700-sub">고객과 운영팀에 보이는 업체 정보예요.</p>
    <UiSkeleton v-if="!profile" class="mt-6 h-64" />
    <div v-else class="mt-6 grid gap-4">
      <BusinessStatusSwitch :profile="profile" />
      <PartnerProfileForm :profile="profile" />
    </div>
  </section>
</template>
