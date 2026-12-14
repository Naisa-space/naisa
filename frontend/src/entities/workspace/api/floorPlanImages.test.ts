import { beforeEach, describe, expect, it, vi } from 'vitest'

import { downloadFloorPlanImage, uploadFloorPlanImage } from './floorPlanImageApi'
import {
  copyFloorPlanImages,
  fetchFloorPlanImage,
  reuploadFloorPlanImages,
  saveFloorPlanImage,
} from './floorPlanImages'

/** IndexedDB 대신 쓰는 저장소. 키는 [워크스페이스 ID, 이미지 ID]다. */
const local = vi.hoisted(() => ({ items: new Map<string, Blob>(), broken: false }))
vi.mock('./database', () => ({
  workspaceRange: (workspaceId: string) => workspaceId,
  runInStore: async (
    _name: string,
    _mode: string,
    action: (store: Record<string, (...args: never[]) => unknown>) => { result: unknown },
  ) => {
    if (local.broken) throw new Error('blocked')
    const key = (value: [string, string]) => value.join('/')
    return action({
      put: (image: Blob, id: [string, string]) => ({ result: local.items.set(key(id), image) }),
      get: (id: [string, string]) => ({ result: local.items.get(key(id)) }),
      getAllKeys: (workspaceId: string) => ({
        result: [...local.items.keys()]
          .filter((item) => item.startsWith(`${workspaceId}/`))
          .map((item) => item.split('/')),
      }),
    }).result
  },
}))
vi.mock('./floorPlanImageApi', () => ({
  uploadFloorPlanImage: vi.fn(),
  downloadFloorPlanImage: vi.fn(),
}))

const LOCAL_ID = '4f8d6f6e-0b1c-4a5e-9d6b-2f0e8c1a7b3c'
const image = new Blob(['png'], { type: 'image/png' })

beforeEach(() => {
  local.items.clear()
  local.broken = false
  // 앞 테스트에서 정한 실패 응답까지 되돌린다.
  vi.resetAllMocks()
})

describe('평면도 이미지', () => {
  it('이 브라우저에 있는 이미지만 서버에 다시 올린다', async () => {
    local.items.set('7/a', image)

    await reuploadFloorPlanImages('7', ['a', 'a', 'gone'])

    expect(uploadFloorPlanImage).toHaveBeenCalledOnce()
    expect(uploadFloorPlanImage).toHaveBeenCalledWith('7', 'a', image)
    await reuploadFloorPlanImages(LOCAL_ID, ['a'])
    expect(uploadFloorPlanImage).toHaveBeenCalledOnce()
  })

  it('이 브라우저의 사본을 읽지 못하면 다시 올리지 못한 것으로 알린다', async () => {
    local.broken = true
    await expect(reuploadFloorPlanImages('7', ['a'])).rejects.toThrow('blocked')
  })

  it('이 브라우저에만 있는 워크스페이스는 서버에 올리지 않는다', async () => {
    await saveFloorPlanImage(LOCAL_ID, 'a', image)
    expect(uploadFloorPlanImage).not.toHaveBeenCalled()
    await expect(fetchFloorPlanImage(LOCAL_ID, 'a')).resolves.toBe(image)
    await expect(fetchFloorPlanImage(LOCAL_ID, 'b')).resolves.toBeUndefined()
    expect(downloadFloorPlanImage).not.toHaveBeenCalled()
  })

  it('함께 편집하면 서버에 올리고, 이 브라우저에 두지 못해도 성공이다', async () => {
    await saveFloorPlanImage('7', 'a', image)
    expect(uploadFloorPlanImage).toHaveBeenCalledWith('7', 'a', image)
    expect(local.items.get('7/a')).toBe(image)

    local.broken = true
    await expect(saveFloorPlanImage('7', 'b', image)).resolves.toBeUndefined()
  })

  it('서버에 올리지 못하면 실패하고 이 브라우저에도 두지 않는다', async () => {
    vi.mocked(uploadFloorPlanImage).mockRejectedValue(new Error('offline'))
    await expect(saveFloorPlanImage('7', 'a', image)).rejects.toThrow('offline')
    expect(local.items.has('7/a')).toBe(false)
  })

  it('이 브라우저에 없으면 서버에서 받아 다음에는 이 브라우저에서 연다', async () => {
    vi.mocked(downloadFloorPlanImage).mockResolvedValue(image)
    await expect(fetchFloorPlanImage('7', 'a')).resolves.toBe(image)
    await expect(fetchFloorPlanImage('7', 'a')).resolves.toBe(image)
    expect(downloadFloorPlanImage).toHaveBeenCalledTimes(1)

    vi.mocked(downloadFloorPlanImage).mockResolvedValue(undefined)
    await expect(fetchFloorPlanImage('7', 'missing')).resolves.toBeUndefined()
  })

  it('서버로 옮기면 이 브라우저의 이미지를 모두 올린다', async () => {
    local.items.set(`${LOCAL_ID}/a`, image)
    local.items.set(`${LOCAL_ID}/b`, image)
    await copyFloorPlanImages(LOCAL_ID, '7')
    expect(
      vi
        .mocked(uploadFloorPlanImage)
        .mock.calls.map(([, id]) => id)
        .sort(),
    ).toEqual(['a', 'b'])
    expect(local.items.has('7/a')).toBe(true)
  })
})
