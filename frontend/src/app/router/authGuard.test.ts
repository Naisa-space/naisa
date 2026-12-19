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

describe('업체 전용 화면 가드', () => {
  const partnerRoute = route({
    fullPath: '/partner/console/profile', name: 'partner-profile', meta: { requiresRole: 'PARTNER' },
  })
  const authOf = (role: string, refreshedRole?: string) => ({
    checkAuth: vi.fn().mockResolvedValue('authenticated'),
    refreshUser: vi.fn().mockResolvedValue(refreshedRole ? { role: refreshedRole } : null),
    user: { signupCompleted: true, mibtOnboardingStatus: 'SKIPPED', role },
  }) as never

  it('비로그인 사용자는 로그인 후 돌아오게 한다', async () => {
    const guard = createAuthGuard(() => ({ checkAuth: vi.fn().mockResolvedValue('anonymous') }) as never)
    await expect(guard(partnerRoute)).resolves.toEqual({
      name: 'login', query: { next: '/partner/console/profile' },
    })
  })

  it('PARTNER는 신청을 조회하지 않고 들어간다', async () => {
    const load = vi.fn()
    await expect(createAuthGuard(() => authOf('PARTNER'), load)(partnerRoute)).resolves.toBe(true)
    expect(load).not.toHaveBeenCalled()
  })

  it('신청이 없으면 신청 화면, 심사 중·반려면 상태 화면으로 보낸다', async () => {
    await expect(createAuthGuard(() => authOf('USER'), vi.fn().mockResolvedValue(null))(partnerRoute))
      .resolves.toEqual({ name: 'partner-apply' })
    await expect(createAuthGuard(() => authOf('USER'),
      vi.fn().mockResolvedValue({ approvalStatus: 'PENDING' }))(partnerRoute))
      .resolves.toEqual({ name: 'partner-status' })
    await expect(createAuthGuard(() => authOf('USER'), vi.fn().mockRejectedValue(new Error('offline')))(partnerRoute))
      .resolves.toEqual({ name: 'partner-status' })
  })

  it('승인됐는데 역할이 오래됐으면 토큰을 갱신해 최신 역할로 들어간다', async () => {
    const auth = authOf('USER', 'PARTNER')
    await expect(createAuthGuard(() => auth, vi.fn().mockResolvedValue({ approvalStatus: 'APPROVED' }))(partnerRoute))
      .resolves.toBe(true)
    expect((auth as unknown as { refreshUser: ReturnType<typeof vi.fn> }).refreshUser).toHaveBeenCalled()
  })
})

describe('관리자 화면 가드', () => {
  const adminRoute = route({ fullPath: '/admin', name: 'admin-dashboard', meta: { requiresRole: 'ADMIN' } })
  const authOf = (role: string, refreshedRole?: string) => ({
    checkAuth: vi.fn().mockResolvedValue('authenticated'),
    refreshUser: vi.fn().mockResolvedValue(refreshedRole ? { role: refreshedRole } : { role }),
    user: { signupCompleted: true, mibtOnboardingStatus: 'SKIPPED', role },
  }) as never

  it('ADMIN은 들어가고, 아니면 최신 역할을 한 번 확인한 뒤 홈으로 보낸다', async () => {
    await expect(createAuthGuard(() => authOf('ADMIN'))(adminRoute)).resolves.toBe(true)
    await expect(createAuthGuard(() => authOf('PARTNER'))(adminRoute)).resolves.toEqual({ name: 'home' })
    await expect(createAuthGuard(() => authOf('USER', 'ADMIN'))(adminRoute)).resolves.toBe(true)
  })

  it('비로그인 사용자는 로그인으로 보낸다', async () => {
    const guard = createAuthGuard(() => ({ checkAuth: vi.fn().mockResolvedValue('anonymous') }) as never)
    await expect(guard(adminRoute)).resolves.toEqual({ name: 'login', query: { next: '/admin' } })
  })
})
