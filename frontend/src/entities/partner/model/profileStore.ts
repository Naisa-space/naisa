import { defineStore } from 'pinia'
import { ref } from 'vue'

import { ApiClientError } from '@/shared/api'

import { fetchPartnerOptions, fetchPartnerProfile } from '../api/partnerProfileApi'
import type { PartnerOptions, PartnerProfile } from './types'

/** 업체 전용 화면이 함께 쓰는 본인 업체 프로필과 선택 항목. 변경 API의 응답을 `apply`로 반영한다. */
export const usePartnerProfileStore = defineStore('partner-profile', () => {
  const profile = ref<PartnerProfile | null>(null)
  const options = ref<PartnerOptions | null>(null)
  const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')
  const errorCode = ref<string | null>(null)

  async function load(): Promise<void> {
    status.value = 'loading'
    errorCode.value = null
    try {
      const [nextProfile, nextOptions] = await Promise.all([fetchPartnerProfile(), fetchPartnerOptions()])
      profile.value = nextProfile
      options.value = nextOptions
      status.value = 'ready'
    } catch (error) {
      errorCode.value = error instanceof ApiClientError ? error.code : 'UNKNOWN'
      status.value = 'error'
    }
  }

  function apply(next: PartnerProfile): void {
    profile.value = next
    status.value = 'ready'
  }

  return { profile, options, status, errorCode, load, apply }
})
