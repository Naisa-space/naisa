<script setup lang="ts">
import { UiAlert, UiButton, UiModal, UiTextField } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import { isStaleMatchError, type MatchAction, matchErrorMessage, type MovingMatch, runMatchAction } from '@/entities/moving-match'

import { actionTexts } from '../model/actions'

/**
 * 지금 할 수 있는 매칭 동작. 버튼은 서버가 준 actions로만 보이고, 모두 확인 창을 거친다.
 * 처리 중에는 다시 누를 수 없다. 상태가 먼저 바뀌었으면 stale로 알려 화면이 최신 상태를 다시 읽는다.
 */
defineOptions({ inheritAttrs: false })
const props = defineProps<{ match: MovingMatch }>()
const emit = defineEmits<{ changed: [match: MovingMatch]; stale: [message: string] }>()
const open = ref(false)
const action = ref<MatchAction | null>(null)
const text = computed(() => action.value && actionTexts[action.value])
const reason = ref('')
const submitted = ref(false)
const busy = ref(false)
const error = ref('')
const buttons = computed(() => props.match.actions.flatMap((name) => {
  const found = actionTexts[name]
  return found ? [{ name, text: found }] : []
}))
const reasonError = computed(() =>
  submitted.value && text.value?.reason?.required && !reason.value.trim() ? '사유를 입력해 주세요.' : '')

function start(name: MatchAction): void {
  action.value = name
  reason.value = ''
  submitted.value = false
  error.value = ''
  open.value = true
}
// Esc나 닫기로 처리 중에 닫히면 결과를 놓치므로 다시 연다.
watch(open, (opened) => { if (!opened && busy.value) open.value = true })

async function run(): Promise<void> {
  submitted.value = true
  if (busy.value || !action.value || reasonError.value) return
  busy.value = true
  error.value = ''
  try {
    const changed = await runMatchAction(props.match, action.value, reason.value.trim() || undefined)
    busy.value = false
    open.value = false
    emit('changed', changed)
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
  <div v-if="buttons.length > 0" v-bind="$attrs" class="flex flex-wrap justify-end gap-2" data-testid="match-actions">
    <UiButton v-for="button in buttons" :key="button.name" :variant="button.text.variant" :disabled="busy" @click="start(button.name)">
      {{ button.text.label }}
    </UiButton>
  </div>
  <UiModal v-model:open="open" :title="text?.title ?? ''" persistent>
    <form v-if="text" novalidate @submit.prevent="run">
      <p class="text-gray700-sub">{{ text.description }}</p>
      <UiTextField
        v-if="text.reason" v-model="reason" class="mt-4" maxlength="255" :error="reasonError"
        :label="`${text.reason.label} ${text.reason.required ? '(필수)' : '(선택)'}`"
      />
      <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
      <div class="mt-6 flex justify-end gap-2">
        <UiButton variant="ghost" :disabled="busy" @click="open = false">닫기</UiButton>
        <UiButton type="submit" :variant="text.variant === 'dangerline' ? 'danger' : 'primary'" :loading="busy" :loading-text="text.busy">
          {{ text.confirm }}
        </UiButton>
      </div>
    </form>
  </UiModal>
</template>
