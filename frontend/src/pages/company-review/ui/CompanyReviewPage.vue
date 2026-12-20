<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { ref, watch } from 'vue'

import { type CompanyReview, fetchMatchReview, type MatchReview, ReviewCard, reviewErrorMessage } from '@/entities/company-review'
import { fetchProjectMatch, type MovingMatch } from '@/entities/moving-match'
import { DeleteReviewButton, ReviewForm } from '@/features/write-review'

/** 이사를 마친 매칭의 업체 리뷰. 쓰거나 고칠 수 있는지는 서버가 알려 준다. */
const props = defineProps<{ id: string; matchId: string }>()
const match = ref<MovingMatch | null>(null)
const state = ref<MatchReview | null>(null)
const editing = ref(false)
const error = ref('')
const notice = ref<{ text: string; variant: 'success' | 'warning' } | null>(null)
let generation = 0

async function load(): Promise<void> {
  const current = ++generation
  error.value = ''
  try {
    const [loadedMatch, loadedReview] = await Promise.all([
      fetchProjectMatch(Number(props.id), Number(props.matchId)),
      fetchMatchReview(Number(props.id), Number(props.matchId)),
    ])
    if (current !== generation) return
    match.value = loadedMatch
    state.value = loadedReview
    editing.value = false
  } catch (cause) {
    if (current === generation) error.value = reviewErrorMessage(cause)
  }
}
/** 저장한 리뷰는 다시 읽지 않고 바로 보여 준다. 먼저 보낸 조회의 늦은 응답은 버린다. */
function saved(review: CompanyReview): void {
  notice.value = { text: state.value?.review ? '리뷰를 수정했어요.' : '리뷰를 등록했어요. 업체 프로필에 공개돼요.', variant: 'success' }
  generation++
  state.value = { review, canWrite: false, canEdit: true, hidden: false }
  editing.value = false
}
/** 삭제하거나 다른 탭에서 먼저 바뀌면 서버의 최신 상태를 다시 읽는다. */
function refresh(text: string, variant: 'success' | 'warning' = 'success'): void {
  notice.value = { text, variant }
  void load()
}
watch(() => [props.id, props.matchId], () => {
  match.value = state.value = notice.value = null
  void load()
}, { immediate: true })
</script>

<template>
  <section aria-labelledby="review-title">
    <RouterLink :to="`/work-spaces/${id}/matches/${matchId}`" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 매칭 상세
    </RouterLink>
    <h1 id="review-title" class="mt-4 text-black-h1">업체 리뷰</h1>
    <UiAlert v-if="notice" :variant="notice.variant" class="mt-4" role="status" data-testid="review-notice">{{ notice.text }}</UiAlert>
    <UiAlert v-if="error" variant="danger" class="mt-4">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!match || !state" class="mt-6 h-64" />
    <template v-else>
      <p class="mt-2 text-gray700-sub">{{ match.company.name }} · 이사일 {{ match.move.schedule.moveDate }}</p>
      <UiAlert v-if="state.hidden" variant="warning" class="mt-4" data-testid="review-hidden">
        운영 정책에 따라 숨겨진 리뷰예요. 다른 사람에게 보이지 않고 평점에서도 빠졌어요. 고치거나 지울 수 없어요.
      </UiAlert>
      <div class="mt-6">
        <ReviewForm
          v-if="state.canWrite || (editing && state.review)" :key="state.review?.id ?? 'new'"
          :project-id="Number(id)" :match-id="Number(matchId)" :review="state.review ?? undefined"
          @saved="saved" @stale="refresh($event, 'warning')" @cancel="editing = false"
        />
        <ReviewCard v-else-if="state.review" :review="state.review">
          <template v-if="state.canEdit" #actions>
            <div class="mt-4 flex justify-end gap-2">
              <UiButton size="sm" variant="outline" @click="editing = true">수정</UiButton>
              <DeleteReviewButton :review-id="state.review.id" @deleted="refresh('리뷰를 삭제했어요.')" @stale="refresh($event, 'warning')" />
            </div>
          </template>
        </ReviewCard>
        <p v-else class="card-white-base p-5 text-gray700-psm" data-testid="review-unavailable">
          {{ match.state === 'COMPLETED' ? '아직 작성된 리뷰가 없어요. 리뷰는 견적을 요청한 워크스페이스 소유자가 쓸 수 있어요.' : '이사를 마친 뒤에 리뷰를 쓸 수 있어요.' }}
        </p>
      </div>
    </template>
  </section>
</template>
