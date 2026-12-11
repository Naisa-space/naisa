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
      path: '/signup/complete',
      name: 'signup-complete',
      component: () => import('@/pages/signup-complete').then((m) => m.SignupCompletePage),
      meta: { requiresAuth: true },
    },
  ],
})

router.beforeEach(async (to) => {
  if (!to.meta.requiresAuth) return true

  const status = await useAuthStore().checkAuth(true)
  if (status === 'authenticated') {
    const completed = useAuthStore().user?.signupCompleted
    if (!completed && to.name !== 'signup-complete') {
      return { name: 'signup-complete', query: { next: to.fullPath } }
    }
    if (completed && to.name === 'signup-complete') return { name: 'work-spaces' }
    return true
  }

  return {
    name: 'login',
    query: {
      next: to.fullPath,
      ...(status === 'error' ? { error: 'auth_unavailable' } : {}),
    },
  }
})
