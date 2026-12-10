import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

describe('카카오 로그인 진입', () => {
  const saved = new Map<string, string>()
  const assign = vi.fn()

  beforeEach(() => {
    saved.clear()
    assign.mockClear()
    vi.stubGlobal('window', { location: { origin: 'http://localhost:5173', assign } })
    vi.stubGlobal('sessionStorage', {
      getItem: (key: string) => saved.get(key) ?? null,
      setItem: (key: string, value: string) => saved.set(key, value),
      removeItem: (key: string) => saved.delete(key),
    })
    vi.resetModules()
  })

  afterEach(() => vi.unstubAllGlobals())

  it('백엔드 카카오 인가 경로로 이동하고 내부 복귀 경로를 보관한다', async () => {
    const { startKakaoLogin, consumeLoginReturnPath } = await import('./startKakaoLogin')
    startKakaoLogin('/mypage')
    expect(assign).toHaveBeenCalledWith('http://localhost:5173/oauth2/authorization/kakao')
    expect(consumeLoginReturnPath()).toBe('/mypage')
  })

  it('외부 복귀 경로는 저장하지 않는다', async () => {
    const { startKakaoLogin, consumeLoginReturnPath } = await import('./startKakaoLogin')
    startKakaoLogin('//example.com')
    expect(consumeLoginReturnPath()).toBe('/work-spaces')
  })
})
