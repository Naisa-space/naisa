import { onMounted, ref } from 'vue'

import { fetchPartnerOptions, type PartnerOptions } from '@/entities/partner'
import { codeLabel } from '@/entities/quote-offer'

/** 지역·이사 유형·부가 서비스 코드의 이름. 목록을 읽지 못하면 코드를 그대로 보여 준다. */
export function useCodeLabels() {
  const options = ref<PartnerOptions | null>(null)
  onMounted(async () => {
    options.value = await fetchPartnerOptions().catch(() => null)
  })
  return {
    region: (code: string) => codeLabel(options.value?.regions, code),
    moveType: (code: string) => codeLabel(options.value?.moveTypes, code),
    service: (code: string) => codeLabel(options.value?.serviceOptions, code),
  }
}
