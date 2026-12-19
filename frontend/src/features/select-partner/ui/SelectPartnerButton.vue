<script setup lang="ts">
import { UiAlert, UiButton, UiModal, UiTextField } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import { isStaleMatchError, matchErrorMessage, type MovingMatch, selectPartner } from '@/entities/moving-match'
import { OfferTermsList, type ReceivedOffer } from '@/entities/quote-offer'

import { createSelectKey, isPhone } from '../model/selectKey'

/**
 * 업체 선택. 확인 창에서 금액과 조건을 다시 본 뒤 보낸다. 처리 중에는 다시 누를 수 없고 닫히지도 않는다.
 * 그 사이 견적이나 매칭이 바뀌었으면 stale로 알려 화면이 최신 상태를 다시 읽는다.
 */
const props = defineProps<{
  projectId: number
  requestId: number
  offer: ReceivedOffer
  defaultName?: string
  serviceOptions?: { code: string; label: string }[]
}>()
const emit = defineEmits<{ selected: [match: MovingMatch]; stale: [message: string] }>()
const open = ref(false)
const name = ref('')
const phone = ref('')
const submitted = ref(false)
const busy = ref(false)
const error = ref('')
const keyFor = createSelectKey()
const nameError = computed(() => (submitted.value && !name.value.trim() ? '업체가 부를 이름을 입력해 주세요.' : ''))
const phoneError = computed(() => (submitted.value && !isPhone(phone.value) ? '연락처를 010-0000-0000 형식으로 입력해 주세요.' : ''))

function start(): void {
  name.value ||= props.defaultName ?? ''
  submitted.value = false
  error.value = ''
  open.value = true
}
// Esc나 닫기로 처리 중에 닫히면 결과를 놓치므로 다시 연다.
watch(open, (opened) => { if (!opened && busy.value) open.value = true })

async function select(): Promise<void> {
  submitted.value = true
  if (busy.value || nameError.value || phoneError.value) return
  busy.value = true
  error.value = ''
  const input = {
    offerId: props.offer.id,
    offerRevision: props.offer.revision,
    contactName: name.value.trim(),
    contactPhone: phone.value.trim(),
  }
  try {
    const match = await selectPartner(props.projectId, props.requestId, { selectKey: keyFor(JSON.stringify(input)), ...input })
    busy.value = false
    open.value = false
    emit('selected', match)
  } catch (cause) {
    busy.value = false
    if (isStaleMatchError(cause)) {
      open.value = false
      emit('stale', matchErrorMessage(cause))
    } else {
      error.value = matchErrorMessage(cause)
    }
  }
}
</script>

<template>
  <UiButton :aria-label="`${offer.company.name} 선택하기`" @click="start">이 업체 선택하기</UiButton>
  <UiModal v-model:open="open" title="업체 선택 확인" size="wide" persistent>
    <form novalidate @submit.prevent="select">
      <p class="text-gray700-sub"><strong>{{ offer.company.name }}</strong>에 아래 금액과 조건으로 이사를 맡길까요? 업체가 수락하면 매칭이 확정돼요.</p>
      <OfferTermsList class="mt-4" :terms="offer" :service-options="serviceOptions" />
      <div class="mt-5 grid gap-3 sm:grid-cols-2">
        <UiTextField v-model="name" label="이름" maxlength="50" autocomplete="name" :error="nameError" />
        <UiTextField v-model="phone" label="연락처" type="tel" maxlength="20" autocomplete="tel" placeholder="010-0000-0000" :error="phoneError" />
      </div>
      <p class="mt-2 text-gray500-small">
        이름·연락처와 출발지·도착지 상세 주소, 첨부한 배치도는 이 업체가 수락해 매칭이 확정된 뒤에만 이 업체에 공개돼요.
      </p>
      <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
      <div class="mt-6 flex justify-end gap-2">
        <UiButton variant="ghost" :disabled="busy" @click="open = false">더 비교하기</UiButton>
        <UiButton type="submit" :loading="busy" loading-text="선택 중…">이 조건으로 선택하기</UiButton>
      </div>
    </form>
  </UiModal>
</template>
