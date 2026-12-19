<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { CurrentMatchNotice, type MovingMatch } from '@/entities/moving-match'
import { fetchPartnerOptions, type PartnerOption } from '@/entities/partner'
import { fetchOfferComparison, OfferCompareTable, type ReceivedOffer } from '@/entities/quote-offer'
import { useAuthStore } from '@/entities/user'
import { SelectPartnerButton, useSelectable } from '@/features/select-partner'

/** 고른 견적 비교. 고른 견적은 주소의 ids에 있어 새로고침해도 같은 비교를 본다. */
const props = defineProps<{ id: string; requestId: string }>()
const route = useRoute()
const router = useRouter()
const offers = ref<ReceivedOffer[]>([])
const serviceOptions = ref<PartnerOption[]>([])
const status = ref<'loading' | 'ready' | 'error'>('loading')
const ids = computed(() => [...new Set(String(route.query.ids ?? '').split(',').map(Number).filter((id) => Number.isInteger(id) && id > 0))])
const comparable = computed(() => ids.value.length >= 2 && ids.value.length <= 4)
const notice = ref('')
const auth = useAuthStore()
const { match, load: loadSelectable, selectable } = useSelectable()
let generation = 0
fetchPartnerOptions().then((options) => { serviceOptions.value = options.serviceOptions }, () => undefined)

async function load(): Promise<void> {
  const current = ++generation
  if (!comparable.value) return
  status.value = 'loading'
  try {
    const [loaded] = await Promise.all([
      fetchOfferComparison(Number(props.id), Number(props.requestId), ids.value),
      loadSelectable(Number(props.id)),
    ])
    if (current !== generation) return
    offers.value = loaded
    status.value = 'ready'
  } catch {
    if (current === generation) status.value = 'error'
  }
}
watch(() => [props.id, props.requestId, route.query.ids], () => {
  notice.value = ''
  void load()
}, { immediate: true })
const selected = (next: MovingMatch) => router.push(`/work-spaces/${props.id}/matches/${next.id}`)
/** 다른 곳에서 먼저 바뀌었으면 최신 견적과 매칭을 다시 읽어 보여 준다. */
function stale(message: string): void {
  notice.value = message
  void load()
}
</script>

<template>
  <section aria-labelledby="offer-compare-title">
    <RouterLink :to="`/work-spaces/${id}/quotes/${requestId}/offers`" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 받은 견적
    </RouterLink>
    <h1 id="offer-compare-title" class="mt-4 text-black-h1">견적 비교</h1>
    <p class="mt-2 text-gray700-sub">확정 총액은 기본 비용, 상세 항목, 확정 추가 비용을 더한 금액이에요. 조건부 추가 비용은 따로 확인해 주세요.</p>
    <UiAlert v-if="notice" variant="warning" class="mt-4" data-testid="stale-notice">{{ notice }}</UiAlert>
    <UiAlert v-if="!comparable" variant="warning" class="mt-6">받은 견적에서 2~4개를 골라 비교해 주세요.</UiAlert>
    <UiAlert v-else-if="status === 'error'" variant="danger" class="mt-6">
      비교할 견적을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="status === 'loading'" class="mt-6 h-96" />
    <template v-else>
      <CurrentMatchNotice v-if="match" class="mt-6" :match="match" :to="`/work-spaces/${id}/matches/${match.id}`" />
      <OfferCompareTable class="mt-6" :offers="offers" :service-options="serviceOptions">
        <template v-if="offers.some(selectable)" #actions="{ offer }">
          <SelectPartnerButton
            v-if="selectable(offer)"
            :project-id="Number(id)" :request-id="Number(requestId)" :offer="offer" :default-name="auth.user?.displayName"
            :service-options="serviceOptions" @selected="selected" @stale="stale"
          />
        </template>
      </OfferCompareTable>
    </template>
  </section>
</template>
