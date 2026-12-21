<script setup lang="ts">
import { UiTooltip } from '@naisa/ui'

import type { Participant } from '../api/workspaceSocket'

const { participant, small } = defineProps<{
  participant: Pick<Participant, 'userId' | 'displayName'>
  small?: boolean
}>()

/** 같은 사람은 어디서나 같은 색으로 보인다. */
const COLORS = ['bg-evergreen', 'bg-blue700', 'bg-orange700', 'bg-red700', 'bg-pesto']
</script>

<template>
  <UiTooltip :text="participant.displayName">
    <span
      role="img"
      :aria-label="participant.displayName"
      class="inline-flex shrink-0 items-center justify-center rounded-full border-2 border-white text-xs font-bold text-white"
      :class="[COLORS[participant.userId % COLORS.length], small ? 'size-6' : 'size-7']"
    >
      {{ [...participant.displayName][0] }}
    </span>
  </UiTooltip>
</template>
