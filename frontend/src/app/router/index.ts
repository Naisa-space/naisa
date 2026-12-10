import { createRouter, createWebHistory } from 'vue-router'

export const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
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
    },
    {
      // id가 new면 아직 저장하지 않은 새 워크스페이스
      path: '/work-spaces/:id',
      name: 'workspace',
      component: () => import('@/pages/workspace').then((m) => m.WorkspacePage),
      props: true,
      meta: { layout: 'workspace' },
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/pages/login').then((m) => m.LoginPage),
    },
    {
      path: '/mypage',
      name: 'mypage',
      component: () => import('@/pages/mypage').then((m) => m.MyPage),
      meta: { requiresAuth: true },
    },
  ],
})
