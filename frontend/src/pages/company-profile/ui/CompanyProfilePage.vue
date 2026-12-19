<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { type CompanyProfile, fetchCompanyProfile, fetchCompanyReviews, RatingSummary, reviewErrorMessage } from '@/entities/company-review'
import { fetchPartnerOptions, type PartnerOption, type PartnerOptions } from '@/entities/partner'
import { ReviewList } from '@/widgets/review-list'

/** 로그인한 회원이 보는 이사업체 프로필과 리뷰. 업체 연락처는 매칭이 확정된 뒤 매칭 상세에서만 보인다. */
const props = defineProps<{ companyId: string }>()
const router = useRouter()
const profile = ref<CompanyProfile | null>(null)
const options = ref<PartnerOptions | null>(null)
const error = ref('')
let generation = 0
// 이름을 못 읽어도 코드로 보여 준다.
fetchPartnerOptions().then((loaded) => { options.value = loaded }, () => undefined)

async function load(): Promise<void> {
  const current = ++generation
  profile.value = null
  error.value = ''
  try {
    const loaded = await fetchCompanyProfile(Number(props.companyId))
    if (current === generation) profile.value = loaded
  } catch (cause) {
    if (current === generation) error.value = reviewErrorMessage(cause)
  }
}
watch(() => props.companyId, load, { immediate: true })
const reviews = computed(() => {
  const id = Number(props.companyId)
  return (page: number) => fetchCompanyReviews(id, page)
})
const names = (codes: string[], from: PartnerOption[] | undefined) =>
  codes.map((code) => from?.find((option) => option.code === code)?.label ?? code).join(', ') || '등록된 정보가 없어요'
const details = computed(() => profile.value && [
  { label: '활동 지역', value: names(profile.value.regions, options.value?.regions) },
  { label: '이사 유형', value: names(profile.value.moveTypes, options.value?.moveTypes) },
  { label: '부가 서비스', value: names(profile.value.serviceOptions, options.value?.serviceOptions) },
])
/** 견적·매칭 화면에서 들어왔으면 그 화면으로, 주소로 바로 열었으면 작업 목록으로 간다. */
const back = () => (window.history.state?.back ? router.back() : router.push('/work-spaces'))
</script>

<template>
  <section aria-labelledby="company-profile-title">
    <button type="button" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen" @click="back">
      <ArrowLeft class="size-4" aria-hidden="true" /> 돌아가기
    </button>
    <UiAlert v-if="error" variant="danger" class="mt-6">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!profile" class="mt-6 h-64" />
    <template v-else>
      <h1 id="company-profile-title" class="mt-4 text-black-h1 break-words">{{ profile.name }}</h1>
      <p class="mt-2 text-gray700-sub"><RatingSummary :company="profile" /></p>
      <section class="card-white-base mt-6 p-5" aria-label="업체 소개">
        <p class="text-gray700-psm break-words whitespace-pre-wrap">{{ profile.introduction || '등록된 소개가 없어요.' }}</p>
        <dl class="mt-4 grid gap-4 text-gray700-psm sm:grid-cols-3">
          <div v-for="item in details" :key="item.label"><dt class="text-black-h4">{{ item.label }}</dt><dd class="mt-1">{{ item.value }}</dd></div>
        </dl>
      </section>
      <section class="mt-8" aria-labelledby="company-reviews-title">
        <h2 id="company-reviews-title" class="text-black-h2">리뷰</h2>
        <p class="mt-1 text-gray500-small">나이사에서 이 업체와 이사를 마친 고객이 쓴 리뷰예요.</p>
        <ReviewList
          class="mt-4" :fetcher="reviews" empty-title="아직 리뷰가 없어요"
          empty-description="이 업체와 이사를 마친 고객이 리뷰를 쓰면 여기에 보여요."
        />
      </section>
    </template>
  </section>
</template>
