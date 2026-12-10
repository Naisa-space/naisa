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
  ],
})
