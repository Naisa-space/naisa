import { defineStore } from 'pinia'
import { ref } from 'vue'

import { ApiClientError } from '@/shared/api'

import { fetchMyApplication } from '../api/partnerApplicationApi'
import type { PartnerApplication } from './types'

/** 로그인한 회원 본인의 가입 신청. 변경 API가 돌려준 최신 신청을 `apply`로 그대로 반영한다. */
export const usePartnerApplicationStore = defineStore('partner-application', () => {
  const application = ref<PartnerApplication | null>(null)
  const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')
  const errorCode = ref<string | null>(null)
  let request = 0

  async function load(): Promise<PartnerApplication | null> {
    const current = ++request
    status.value = 'loading'
    errorCode.value = null
    try {
      const result = await fetchMyApplication()
      if (current === request) {
        application.value = result
        status.value = 'ready'
      }
      return result
    } catch (error) {
      if (current === request) {
        errorCode.value = error instanceof ApiClientError ? error.code : 'UNKNOWN'
        status.value = 'error'
      }
      return null
    }
  }

  function apply(next: PartnerApplication): void {
    request++
    application.value = next
    status.value = 'ready'
  }

  function reset(): void {
    request++
    application.value = null
    status.value = 'idle'
  }

  return { application, status, errorCode, load, apply, reset }
})
