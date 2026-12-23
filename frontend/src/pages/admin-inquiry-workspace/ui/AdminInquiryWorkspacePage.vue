<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { UiAlert, UiButton, UiSelect } from '@naisa/ui'
import { fetchInquiryWorkspace, fetchInquiryFloorPlan, type Page } from '@/entities/workspace'
import { ReadOnlyLayoutViewer } from '@/widgets/layout-canvas'
import { ApiClientError } from '@/shared/api'

const route = useRoute()
const pages = ref<Page[]>([])
const selectedId = ref('')
const selected = computed(() => pages.value.find((page) => page.id === selectedId.value))
const loading = ref(true)
const error = ref('')
const planUrl = ref('')
const planFailed = ref(false)
const planLoading = ref(false)
let planGeneration = 0
function clearPlan() {
  if (planUrl.value) URL.revokeObjectURL(planUrl.value)
  planUrl.value = ''
}
async function loadPlan() {
  const current = ++planGeneration
  clearPlan()
  planFailed.value = false
  planLoading.value = false
  const imageId = selected.value?.floorPlan?.imageId
  if (!imageId) return
  planLoading.value = true
  try {
    const blob = await fetchInquiryFloorPlan(Number(route.params.inquiryId), imageId)
    if (current === planGeneration) planUrl.value = URL.createObjectURL(blob)
  } catch {
    if (current === planGeneration) planFailed.value = true
  } finally {
    if (current === planGeneration) planLoading.value = false
  }
}
watch(selected, loadPlan)
onBeforeUnmount(() => { planGeneration++; generation++; clearPlan() })
let generation = 0
async function load(): Promise<void> {
  const current = ++generation
  pages.value = []
  loading.value = true
  error.value = ''
  try {
    const result = await fetchInquiryWorkspace(Number(route.params.inquiryId))
    if (current !== generation) return
    pages.value = result.pages
    selectedId.value = result.pages[0]?.id ?? ''
  } catch (cause) {
    if (current !== generation) return
    error.value = cause instanceof ApiClientError && cause.status === 404
      ? '연결된 워크스페이스가 없거나 삭제되었어요.'
      : cause instanceof ApiClientError && [401, 403].includes(cause.status ?? 0)
        ? '이 문의의 워크스페이스를 열람할 권한이 없어요.'
        : '워크스페이스를 불러오지 못했어요.'
  } finally {
    if (current === generation) loading.value = false
  }
}
watch(() => route.params.inquiryId, load, { immediate: true })
</script>

<template>
  <section aria-labelledby="inquiry-workspace-title">
    <RouterLink :to="{ name: 'admin-inquiries' }" class="text-evergreen-a">문의 목록으로</RouterLink>
    <h1 id="inquiry-workspace-title" class="mt-4 text-black-h1">문의 #{{ route.params.inquiryId }} 워크스페이스</h1>
    <p class="my-4 text-gray700-psm">읽기 전용 · 서버에 저장된 평면도와 가구 배치예요. 마우스나 손가락으로 회전·확대할 수 있어요.</p>
    <p v-if="loading" role="status">워크스페이스를 불러오는 중…</p>
    <UiAlert v-else-if="error" variant="danger">
      {{ error }}
      <template #action><UiButton size="sm" variant="outline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <template v-else>
      <label for="inquiry-page" class="mb-4 grid max-w-sm gap-2 text-gray700-label">페이지
        <UiSelect id="inquiry-page" v-model="selectedId" :options="pages.map((page) => ({ value: page.id, label: page.name }))" />
      </label>
      <ReadOnlyLayoutViewer v-if="selected" :key="selected.id" :page="selected" />
      <p v-else class="text-gray500-small">저장된 페이지가 없어요.</p>
      <p v-if="planLoading" role="status" class="mt-4">평면도 이미지를 불러오는 중…</p>
      <UiAlert v-else-if="planFailed" variant="warning" class="mt-4">
        평면도 이미지를 불러오지 못했어요. 3D 배치는 계속 확인할 수 있어요.
        <template #action><UiButton size="sm" variant="outline" @click="loadPlan">다시 시도</UiButton></template>
      </UiAlert>
      <img v-else-if="planUrl" :src="planUrl" alt="저장된 평면도" class="mt-4 max-h-[32rem] max-w-full object-contain" />
    </template>
  </section>
</template>
