import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { fetchProjects } from '../api/projectApi'
import { useProjectStore } from './projectStore'

vi.mock('../api/projectApi', () => ({ fetchProjects: vi.fn() }))

const project = {
  id: 31,
  workspaceId: 31,
  name: '우리 집 이사',
  moveDate: '2027-02-20',
  address: null,
  role: 'OWNER' as const,
  owner: { id: 7, displayName: '나이사' },
  participantCount: 0,
  createdAt: '2026-12-10T09:30:00',
  updatedAt: '2026-12-10T09:30:00',
}

describe('프로젝트 목록 상태', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.resetAllMocks()
  })

  it('페이지와 프로젝트 역할을 API 응답 그대로 보관한다', async () => {
    vi.mocked(fetchProjects).mockResolvedValue({
      content: [project], page: 1, size: 20, totalElements: 21, totalPages: 2,
    })
    const store = useProjectStore()

    await store.load(1)

    expect(fetchProjects).toHaveBeenCalledWith(1)
    expect(store.status).toBe('ready')
    expect(store.items).toEqual([project])
    expect(store.totalPages).toBe(2)
  })

  it('조회 실패 후 다시 시도하면 오류 상태에서 회복한다', async () => {
    vi.mocked(fetchProjects)
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
    const store = useProjectStore()

    await store.load(0)
    expect(store.status).toBe('error')
    await store.load(0)
    expect(store.status).toBe('ready')
    expect(store.items).toEqual([])
  })
})
