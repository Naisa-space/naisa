import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/entities/user'

export const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  scrollBehavior(to) {
    return to.hash ? { el: to.hash } : { top: 0 }
  },
  routes: [
    {
      path: '/',
      name: 'home',
      component: () => import('@/pages/home').then((m) => m.HomePage),
    },
    {
      path: '/work-spaces',
      name: 'work-spaces',
      component: () => import('@/pages/work-spaces').then((m) => m.WorkSpacesPage),
      meta: { requiresAuth: true },
    },
    {
      // 서버 프로젝트 ID를 워크스페이스 식별자로 사용한다.
      path: '/work-spaces/:id',
      name: 'workspace',
      component: () => import('@/pages/workspace').then((m) => m.WorkspacePage),
      props: true,
      meta: { layout: 'workspace', requiresAuth: true },
    },
    {
      // 협업자 초대 링크. 로그인하지 않았으면 로그인한 뒤 돌아온다.
      path: '/invite/:code',
      name: 'invite',
      component: () => import('@/pages/invite').then((m) => m.InvitePage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      path: '/shared/layouts/:token',
      name: 'shared-layout',
      component: () => import('@/pages/shared-layout').then((m) => m.SharedLayoutPage),
      props: true,
      meta: { anonymous: true, layout: 'shared' },
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/pages/login').then((m) => m.LoginPage),
    },
    {
      path: '/auth/callback',
      name: 'auth-callback',
      component: () => import('@/pages/auth-callback').then((m) => m.AuthCallbackPage),
    },
    {
      path: '/mypage',
      name: 'mypage',
      component: () => import('@/pages/mypage').then((m) => m.MyPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/mibt',
      name: 'mibt-intro',
      component: () => import('@/pages/mibt-intro').then((m) => m.MibtIntroPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/mibt/onboarding',
      name: 'mibt-onboarding',
      component: () => import('@/pages/mibt-intro').then((m) => m.MibtIntroPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/mibt/test/:mode(quick|detailed)',
      name: 'mibt-test',
      component: () => import('@/pages/mibt-test').then((m) => m.MibtTestPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/mibt/results/:resultId(\\d+)',
      name: 'mibt-result',
      component: () => import('@/pages/mibt-result').then((m) => m.MibtResultPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/signup/complete',
      name: 'signup-complete',
      component: () => import('@/pages/signup-complete').then((m) => m.SignupCompletePage),
      meta: { requiresAuth: true },
    },
  ],
})

router.beforeEach(async (to) => {
  if (to.meta.anonymous) return true
  const auth = useAuthStore()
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
})
