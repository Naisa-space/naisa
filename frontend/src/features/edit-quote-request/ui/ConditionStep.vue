<script setup lang="ts">
import type { QuoteForm } from '../model/quoteForm'
import SiteConditionFields from './SiteConditionFields.vue'

/** 3단계: 출발지·도착지 작업 환경 */
const form = defineModel<QuoteForm>({ required: true })
</script>

<template>
  <div class="grid gap-8 lg:grid-cols-2">
    <SiteConditionFields v-model="form.originCondition" legend="출발지" />
    <SiteConditionFields v-model="form.destinationCondition" legend="도착지" />
  </div>
</template>
