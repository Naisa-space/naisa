import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import { createSharedWorkspace, type SharedWorkspace } from './sharedWorkspaceApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn() },
  getCsrfToken: vi.fn(async () => 'token'),
}))

const project = (values: Partial<SharedWorkspace>) =>
  ({
    id: 7,
    workspaceId: 7,
    name: '성수동 집',
    moveDate: null,
    address: '서울 성동구',
    role: 'OWNER',
    ...values,
  }) as SharedWorkspace
const respond = (data: SharedWorkspace) => ({ data: { success: true, data } }) as never

beforeEach(() => vi.clearAllMocks())

describe('서버 워크스페이스 만들기', () => {
  it('새로 만들면 그대로 돌려준다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond(project({ moveDate: '2027-03-01' })))
    const created = await createSharedWorkspace({
      name: '성수동 집',
      moveDate: '2027-03-01',
      createKey: 'key',
    })
    expect(created.moveDate).toBe('2027-03-01')
    expect(apiClient.put).not.toHaveBeenCalled()
  })

  it('취소한 요청이 먼저 만든 프로젝트를 돌려받으면 지금 고른 값으로 맞춘다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond(project({ name: '예전 이름' })))
    vi.mocked(apiClient.put).mockResolvedValue(respond(project({ moveDate: '2027-03-01' })))
    const created = await createSharedWorkspace({
      name: '성수동 집',
      moveDate: '2027-03-01',
      createKey: 'key',
    })
    expect(apiClient.put).toHaveBeenCalledWith(
      '/projects/7',
      { name: '성수동 집', moveDate: '2027-03-01', address: '서울 성동구' },
      expect.anything(),
    )
    expect(created.moveDate).toBe('2027-03-01')
  })
})
