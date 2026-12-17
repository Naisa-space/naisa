<script setup lang="ts">
import { onMounted, ref } from 'vue'

import { fetchPartnerOptions, type PartnerOption } from '@/entities/partner'

import type { QuoteForm } from '../model/quoteForm'
import LocationFields from './LocationFields.vue'

/** 1단계: 출발지·도착지 */
const form = defineModel<QuoteForm>({ required: true })
const regions = ref<PartnerOption[]>([])
onMounted(async () => {
  try {
    regions.value = (await fetchPartnerOptions()).regions
  } catch {
    regions.value = []
  }
})
</script>

<template>
  <div class="grid gap-8 lg:grid-cols-2">
    <LocationFields v-model="form.origin" legend="출발지" :regions="regions" />
    <LocationFields v-model="form.destination" legend="도착지" :regions="regions" />
  </div>
</template>
