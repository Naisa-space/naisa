import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { fetchServerVersion, fetchServerVersions } from '../api/versionApi'
import { fetchVersions } from '../api/versionRepository'
import { useVersionStore } from './versionStore'

vi.mock('../api/versionApi', () => ({
  fetchServerVersions: vi.fn(),
  fetchServerVersion: vi.fn(),
  saveServerVersion: vi.fn(),
}))
vi.mock('../api/versionRepository', () => ({
  fetchVersions: vi.fn(),
  saveVersion: vi.fn(),
  deleteVersion: vi.fn(),
}))

const at = (time: string) => `2026-12-11T${time}:00.000Z`
const serverVersion = (id: string, time: string) => ({
  id,
  workspaceId: '7',
  name: '',
  createdAt: at(time),
  pageCount: 1,
  savedBy: '소유자',
})
const localVersion = (id: string, time: string) => ({
  ...serverVersion(id, time),
  savedBy: undefined,
  pages: [],
})

beforeEach(() => {
  setActivePinia(createPinia())
  vi.clearAllMocks()
})

describe('버전 기록', () => {
  it('함께 편집하는 워크스페이스는 서버 버전과 옮기기 전 이 브라우저의 버전을 시간순으로 함께 보여 준다', async () => {
    vi.mocked(fetchServerVersions).mockResolvedValue([
      serverVersion('2', '12:00'),
      serverVersion('1', '10:00'),
    ])
    vi.mocked(fetchVersions).mockResolvedValue([localVersion('a', '11:00')])
    const versions = useVersionStore()
    await versions.load('7')
    expect(versions.items.map(({ id, local }) => [id, !!local])).toEqual([
      ['2', false],
      ['a', true],
      ['1', false],
    ])
  })

  it('이 브라우저의 기록을 읽지 못해도 서버 기록은 보여 준다', async () => {
    vi.mocked(fetchServerVersions).mockResolvedValue([serverVersion('1', '10:00')])
    vi.mocked(fetchVersions).mockRejectedValue(new Error('blocked'))
    const versions = useVersionStore()
    await versions.load('7')
    expect(versions.status).toBe('ready')
    expect(versions.items).toHaveLength(1)
  })

  it('이 브라우저에만 있는 워크스페이스는 서버에 묻지 않는다', async () => {
    vi.mocked(fetchVersions).mockResolvedValue([localVersion('a', '11:00')])
    const versions = useVersionStore()
    await versions.load('4f8d6f6e-0b1c-4a5e-9d6b-2f0e8c1a7b3c')
    expect(fetchServerVersions).not.toHaveBeenCalled()
    expect(versions.items[0]?.local).toBeUndefined()
  })

  it('다시 받다가 실패하면 보이던 목록을 그대로 둔다', async () => {
    vi.mocked(fetchServerVersions).mockResolvedValueOnce([serverVersion('1', '10:00')])
    vi.mocked(fetchVersions).mockResolvedValue([])
    const versions = useVersionStore()
    await versions.load('7')
    vi.mocked(fetchServerVersions).mockRejectedValueOnce(new Error('offline'))
    await versions.load('7', true)
    expect(versions.status).toBe('ready')
    expect(versions.items).toHaveLength(1)
  })

  it('서버 버전은 열 때 페이지를 받는다', async () => {
    const versions = useVersionStore()
    vi.mocked(fetchServerVersion).mockResolvedValue({ ...serverVersion('1', '10:00'), pages: [] })
    await versions.open(serverVersion('1', '10:00'))
    expect(fetchServerVersion).toHaveBeenCalledWith('7', '1')
    await versions.open(localVersion('a', '11:00'))
    expect(fetchServerVersion).toHaveBeenCalledTimes(1)
  })
})
