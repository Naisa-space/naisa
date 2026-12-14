import type { RouteLocationNormalized } from 'vue-router'

import { useAuthStore } from '@/entities/user'

type AuthStore = ReturnType<typeof useAuthStore>

export function createAuthGuard(getAuth: () => AuthStore = useAuthStore) {
  return async (to: RouteLocationNormalized) => {
    if (to.meta.anonymous) return true
    const auth = getAuth()
    const status = await auth.checkAuth(Boolean(to.meta.requiresAuth))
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
      return true
    }

    if (!to.meta.requiresAuth) return true

    return {
      name: 'login',
      query: {
        next: to.fullPath,
        ...(status === 'error' ? { error: 'auth_unavailable' } : {}),
      },
    }
  }
}
