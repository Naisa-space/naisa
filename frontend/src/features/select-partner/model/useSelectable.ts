import { computed, ref } from 'vue'

import { fetchCurrentMatch, type MatchSummary } from '@/entities/moving-match'
import { fetchProject } from '@/entities/project'
import type { ReceivedOffer } from '@/entities/quote-offer'

/**
 * 지금 업체를 고를 수 있는지. 프로젝트 소유자이고 진행 중인 매칭이 없을 때만 버튼을 보인다.
 * 화면 안내용이며 서버가 선택할 때 다시 확인한다.
 */
export function useSelectable() {
  const owner = ref(false)
  const match = ref<MatchSummary | null>(null)
  const loaded = ref(false)
  const canSelect = computed(() => loaded.value && owner.value && !match.value)

  async function load(projectId: number): Promise<void> {
    const [project, current] = await Promise.all([fetchProject(projectId), fetchCurrentMatch(projectId)])
    owner.value = project.role === 'OWNER'
    match.value = current
    loaded.value = true
  }
  return { match, load, selectable: (offer: ReceivedOffer) => canSelect.value && offer.state === 'VALID' }
}
