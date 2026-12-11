import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import { fetchInviteLink, inviteUrl, joinInvite, saveInviteLink } from './memberApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn() },
  getCsrfToken: vi.fn(async () => 'token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const csrf = { headers: { 'X-XSRF-TOKEN': 'token' } }

beforeEach(() => vi.clearAllMocks())

describe('협업자 초대 API', () => {
  it('초대 링크가 없으면 null을 돌려준다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond())
    await expect(fetchInviteLink(7)).resolves.toBeNull()
    expect(apiClient.get).toHaveBeenCalledWith('/projects/7/invite-link')
  })

  it('비밀번호를 바꾸지 않을 때는 비밀번호를 보내지 않는다', async () => {
    vi.mocked(apiClient.put).mockResolvedValue(respond({ code: 'c' }))
    await saveInviteLink(7, { role: 'VIEWER', passwordRequired: true })
    expect(apiClient.put).toHaveBeenCalledWith(
      '/projects/7/invite-link',
      { role: 'VIEWER', passwordRequired: true },
      csrf,
    )
  })

  it('비밀번호 없는 링크로 참여하면 빈 본문을 보낸다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond({ projectId: 7 }))
    await joinInvite('abc_DEF-123')
    expect(apiClient.post).toHaveBeenCalledWith('/invites/abc_DEF-123/join', {}, csrf)

    await joinInvite('a/b', '0420')
    expect(apiClient.post).toHaveBeenLastCalledWith(
      '/invites/a%2Fb/join',
      { password: '0420' },
      csrf,
    )
  })

  it('초대 링크 주소는 지금 사이트 주소를 쓴다', () => {
    vi.stubGlobal('window', { location: { origin: 'https://naisa.example' } })
    expect(inviteUrl('abc')).toBe('https://naisa.example/invite/abc')
    vi.unstubAllGlobals()
  })
})
