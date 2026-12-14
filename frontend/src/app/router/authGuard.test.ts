import { describe, expect, it, vi } from 'vitest'
import type { RouteLocationNormalized } from 'vue-router'

import { createAuthGuard } from './authGuard'

const route = (overrides: Partial<RouteLocationNormalized>): RouteLocationNormalized => ({
  fullPath: '/',
  hash: '',
  matched: [],
  meta: {},
  name: 'home',
  params: {},
  path: '/',
  query: {},
  redirectedFrom: undefined,
  ...overrides,
}) as RouteLocationNormalized

describe('인증 라우터 가드', () => {
  it('공개 공유 경로에서는 auth store조차 초기화하지 않는다', async () => {
    const getAuth = vi.fn(() => { throw new Error('호출되면 안 됨') })
    const guard = createAuthGuard(getAuth as never)

    await expect(
      guard(route({ name: 'shared-layout', meta: { anonymous: true, layout: 'shared' } })),
    ).resolves.toBe(true)
    expect(getAuth).not.toHaveBeenCalled()
  })

  it('공개 경로에서 보호 경로로 이동하면 인증을 확인한다', async () => {
    const checkAuth = vi.fn().mockResolvedValue('anonymous')
    const guard = createAuthGuard(() => ({ checkAuth, user: null }) as never)

    await expect(
      guard(route({ fullPath: '/work-spaces', meta: { requiresAuth: true }, name: 'work-spaces' })),
    ).resolves.toEqual({ name: 'login', query: { next: '/work-spaces' } })
    expect(checkAuth).toHaveBeenCalledWith(true)
  })
})
