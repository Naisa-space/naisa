import type { RouteLocationNormalized, RouteLocationRaw } from 'vue-router'

import { fetchMyApplication, type PartnerApplication } from '@/entities/partner'
import { useAuthStore } from '@/entities/user'
import { requestLogin } from '@/shared/ui'

type AuthStore = ReturnType<typeof useAuthStore>
type LoadApplication = () => Promise<PartnerApplication | null>
type PromptLogin = typeof requestLogin

export function createAuthGuard(
  getAuth: () => AuthStore = useAuthStore,
  loadApplication: LoadApplication = fetchMyApplication,
  promptLogin: PromptLogin = requestLogin,
) {
  return async (to: RouteLocationNormalized, from?: RouteLocationNormalized) => {
    if (to.meta.anonymous) return true
    const auth = getAuth()
    const status = await auth.checkAuth(Boolean(to.meta.requiresAuth || to.meta.requiresRole))
    if (status === 'authenticated') {
      const user = auth.user
      const completed = user?.signupCompleted
      if (!completed && to.name !== 'signup-complete') {
        return { name: 'signup-complete', query: { next: to.fullPath } }
      }
      if (completed && to.name === 'signup-complete') return { name: 'work-spaces' }
      const isMibtOnboardingRoute = to.name === 'mibt-onboarding'
        || (to.name === 'mibt-test' && to.params.mode === 'quick' && to.query.onboarding === '1')
        || to.name === 'mibt-result'
      if (completed && user?.mibtOnboardingStatus === 'PENDING' && !isMibtOnboardingRoute) {
        return { name: 'mibt-onboarding' }
      }
      if (completed && user?.mibtOnboardingStatus !== 'PENDING' && to.name === 'mibt-onboarding') {
        return { name: 'home' }
      }
      if (to.meta.requiresRole === 'PARTNER' && user?.role !== 'PARTNER') {
        return partnerRedirect(auth, loadApplication)
      }
      if (to.meta.requiresRole === 'ADMIN' && user?.role !== 'ADMIN') {
        // 화면에 남은 역할이 오래됐을 수 있어 한 번 갱신해 본다. 그래도 아니면 홈으로 보낸다.
        const refreshed = await auth.refreshUser()
        return refreshed?.role === 'ADMIN' ? true : { name: 'home' }
      }
      return true
    }

    if (!to.meta.requiresAuth && !to.meta.requiresRole) return true

    // 로그인 화면으로 바로 보내지 않고, 지금 화면 위에 로그인 안내 모달을 띄운다.
    // 주소를 직접 열어 보던 화면이 없으면 홈을 깔고 그 위에 띄운다.
    promptLogin(to.fullPath, status === 'error' ? 'error' : 'anonymous')
    const hasCurrentPage = Boolean(from?.matched.length)
    return hasCurrentPage ? false : { name: 'home' }
  }
}

/**
 * 업체 전용 화면에 들어갈 수 없는 회원의 안내. 승인됐는데 화면의 역할이 오래됐으면
 * 기존 토큰 갱신 흐름으로 최신 역할을 받아 들여보낸다. 신청이 없으면 신청, 있으면 상태 화면이다.
 */
async function partnerRedirect(auth: AuthStore, loadApplication: LoadApplication): Promise<true | RouteLocationRaw> {
  let application: PartnerApplication | null
  try {
    application = await loadApplication()
  } catch {
    return { name: 'partner-status' }
  }
  if (application?.approvalStatus === 'APPROVED') {
    const refreshed = await auth.refreshUser()
    if (refreshed?.role === 'PARTNER') return true
  }
  return application ? { name: 'partner-status' } : { name: 'partner-apply' }
}
