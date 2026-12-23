<script setup lang="ts">
import { ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { CircleCheck } from '@lucide/vue'

import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { UiAlert, UiButton } from '@naisa/ui'

import { InquiryForm, trySubmitInquiry } from '@/features/send-inquiry'
import { useAuthStore } from '@/entities/user'
import { fetchProjects, type Project } from '@/entities/project'

/** 문의·피드백 보내기. 로그인하지 않아도 보낼 수 있다. */
const sent = ref(false)
const formKey = ref(0)
const auth = useAuthStore()
const route = useRoute()
const workspaces = ref<Project[]>([])
const loading = ref(false)
const loadFailed = ref(false)
const initialWorkspaceId = ref<number>()
let generation = 0
async function loadWorkspaces(): Promise<void> {
  const current = ++generation
  workspaces.value = []
  initialWorkspaceId.value = undefined
  if (!auth.user?.signupCompleted) return
  loading.value = true
  loadFailed.value = false
  try {
    const loaded: Project[] = []
    for (let page = 0; ; page++) {
      const result = await fetchProjects(page, 100)
      loaded.push(...result.content)
      if (page + 1 >= result.totalPages) break
    }
    if (current !== generation) return
    workspaces.value = loaded
    const requested = Number(route.query.workspaceId)
    if (loaded.some((item) => item.id === requested)) initialWorkspaceId.value = requested
  } catch {
    if (current === generation) loadFailed.value = true
  } finally {
    if (current === generation) loading.value = false
  }
}
watch(() => auth.user?.id, loadWorkspaces, { immediate: true })

function again(): void {
  sent.value = false
  formKey.value += 1
}
</script>

<template>
  <section
    aria-labelledby="inquiry-title"
    class="card-white-base mx-auto grid max-w-4xl items-start overflow-hidden md:grid-cols-[2fr_3fr]"
  >
    <div class="flex flex-col items-center gap-4 bg-green50 p-8 text-center md:h-full md:justify-center">
      <img
        :src="characterClipboard"
        alt="클립보드를 든 노란 상자 캐릭터"
        width="400"
        height="400"
        class="h-auto w-40 md:w-56"
      />
      <p class="text-gray700-sub">
        궁금한 점, 불편했던 점, 있었으면 하는 기능<br />무엇이든 편하게 알려 주세요.
      </p>
    </div>
    <div class="p-8 md:p-10">
      <h1 id="inquiry-title" class="text-black-h1">문의하기</h1>
      <template v-if="!sent">
        <p class="mt-2 text-gray700-sub">로그인하지 않아도 보낼 수 있어요. 보내 주신 내용은 나이사 팀이 모두 읽어요.</p>
        <UiAlert v-if="loadFailed" variant="warning" class="mt-4">
          워크스페이스 목록을 불러오지 못했어요.
          <template #action><UiButton size="sm" variant="outline" @click="loadWorkspaces">다시 시도</UiButton></template>
        </UiAlert>
        <InquiryForm :key="formKey" class="mt-8" :submit="trySubmitInquiry" :can-attach="!!auth.user?.signupCompleted"
          :workspaces="workspaces" :workspaces-loading="loading" :initial-workspace-id="initialWorkspaceId" @sent="sent = true" />
      </template>
      <div v-else class="mt-8 grid justify-items-start gap-4" role="status">
        <p class="flex items-center gap-2 text-lg font-bold text-evergreen">
          <CircleCheck class="size-6" aria-hidden="true" />
          문의를 보냈어요. 고마워요!
        </p>
        <p class="text-gray700-psm">이메일을 남기셨다면 확인한 뒤 답변을 보내 드릴게요.</p>
        <div class="flex flex-wrap gap-2">
          <RouterLink to="/" class="btn btn-md btn-evergreen-primary">메인으로</RouterLink>
          <UiButton variant="outline" @click="again">문의 하나 더 보내기</UiButton>
        </div>
      </div>
    </div>
  </section>
</template>
