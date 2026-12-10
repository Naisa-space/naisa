<script setup lang="ts">
import { UiButton, UiEmptyState } from '@naisa/ui'
import characterWave from '@naisa/ui/assets/character-wave.webp'

import PanelFrame from './PanelFrame.vue'
</script>

<template>
  <!-- 첫 화면만 있다. 대화는 남이사 AI 계약이 정해진 뒤 연결한다. -->
  <PanelFrame title="남이사 챗봇">
    <UiEmptyState
      class="pt-10"
      :image="characterWave"
      :image-height="120"
      title="안녕하세요, 남이사예요"
      description="배치와 이사 준비에 관한 질문에 답할 수 있도록 준비하고 있어요."
    />
    <template #footer>
      <form class="flex gap-2" @submit.prevent>
        <input
          class="input-white-base"
          aria-label="남이사에게 질문"
          placeholder="아직 질문할 수 없어요"
          disabled
        />
        <UiButton type="submit" disabled>보내기</UiButton>
      </form>
    </template>
  </PanelFrame>
</template>
