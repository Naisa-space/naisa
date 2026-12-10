import { expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import { fetchSharedWorkspaces } from './sharedWorkspaceApi'

it('한 번에 다 받지 못한 워크스페이스는 다음 페이지까지 불러온다', async () => {
  const pages = [[{ id: 1 }, { id: 2 }], [{ id: 3 }]]
  const get = vi.spyOn(apiClient, 'get').mockImplementation(async (_, config) => ({
    data: {
      data: { content: pages[(config!.params as { page: number }).page], totalPages: pages.length },
    },
  }))
  expect((await fetchSharedWorkspaces()).map(({ id }) => id)).toEqual([1, 2, 3])
  expect(get).toHaveBeenCalledTimes(2)
})
