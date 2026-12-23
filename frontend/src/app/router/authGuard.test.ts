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
    const prompt = vi.fn()
    const guard = createAuthGuard(() => ({ checkAuth, user: null }) as never, undefined, prompt)

    await guard(route({ fullPath: '/work-spaces', meta: { requiresAuth: true }, name: 'work-spaces' }))
    expect(checkAuth).toHaveBeenCalledWith(true)
  })
})

describe('로그인 안내 모달', () => {
  const protectedRoute = route({ fullPath: '/mypage', meta: { requiresAuth: true }, name: 'mypage' })
  const guardWith = (status: string, prompt = vi.fn()) => ({
    prompt,
    guard: createAuthGuard(() => ({ checkAuth: vi.fn().mockResolvedValue(status) }) as never, undefined, prompt),
  })

  it('보던 화면이 있으면 이동을 멈추고 그 위에 로그인 안내를 띄운다', async () => {
    const { guard, prompt } = guardWith('anonymous')
    const home = route({ matched: [{}] as never })

    await expect(guard(protectedRoute, home)).resolves.toBe(false)
    expect(prompt).toHaveBeenCalledWith('/mypage', 'anonymous')
  })

  it('주소를 직접 열면 홈을 깔고 로그인 안내를 띄운다', async () => {
    const { guard, prompt } = guardWith('anonymous')
    const start = route({ matched: [], name: undefined })

    await expect(guard(protectedRoute, start)).resolves.toEqual({ name: 'home' })
    expect(prompt).toHaveBeenCalledWith('/mypage', 'anonymous')
  })

  it('로그인 상태를 확인하지 못하면 그 이유로 안내한다', async () => {
    const { guard, prompt } = guardWith('error')

    await guard(protectedRoute)
    expect(prompt).toHaveBeenCalledWith('/mypage', 'error')
  })

  it('로그인이 필요 없는 화면은 안내하지 않는다', async () => {
    const { guard, prompt } = guardWith('anonymous')

    await expect(guard(route({ name: 'home' }))).resolves.toBe(true)
    expect(prompt).not.toHaveBeenCalled()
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

  it('비로그인 사용자에게 로그인 후 돌아올 주소로 안내한다', async () => {
    const prompt = vi.fn()
    const guard = createAuthGuard(() => ({ checkAuth: vi.fn().mockResolvedValue('anonymous') }) as never, undefined, prompt)
    await guard(partnerRoute)
    expect(prompt).toHaveBeenCalledWith('/partner/console/profile', 'anonymous')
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

  it('비로그인 사용자에게 로그인 안내를 띄운다', async () => {
    const prompt = vi.fn()
    const guard = createAuthGuard(() => ({ checkAuth: vi.fn().mockResolvedValue('anonymous') }) as never, undefined, prompt)
    await expect(guard(adminRoute)).resolves.toEqual({ name: 'home' })
    expect(prompt).toHaveBeenCalledWith('/admin', 'anonymous')
  })
})
