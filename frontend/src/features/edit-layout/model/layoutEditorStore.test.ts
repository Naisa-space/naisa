import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  FURNITURE_CATALOG,
  useVersionStore,
  useWorkspaceStore,
  type WorkspaceVersion,
} from '@/entities/workspace'

import type { RoomInput } from '../lib/rooms'
import { useLayoutEditorStore } from './layoutEditorStore'

let saved: WorkspaceVersion[] = []
vi.mock('@/entities/workspace/api/versionRepository', () => ({
  fetchVersions: async () => [...saved].reverse(),
  // IndexedDB처럼 복사해서 보관한다.
  saveVersion: async (version: WorkspaceVersion) => void saved.push(structuredClone(version)),
  deleteVersion: async ({ id }: WorkspaceVersion) =>
    void (saved = saved.filter((item) => item.id !== id)),
}))

const livingRoom: RoomInput = {
  name: '거실',
  width: 4000,
  depth: 3000,
  height: 2300,
  door: 'south',
  window: 'north',
}
const sofa = FURNITURE_CATALOG[0]!

beforeEach(() => {
  vi.useFakeTimers()
  saved = []
  const data = new Map<string, string>()
  vi.stubGlobal('localStorage', {
    getItem: (key: string) => data.get(key) ?? null,
    setItem: (key: string, value: string) => data.set(key, value),
  })
  setActivePinia(createPinia())
})
afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('배치 편집', () => {
  it('첫 방을 만들어야 보관함에 저장된다', async () => {
    const editor = useLayoutEditorStore()
    const library = useWorkspaceStore()
    editor.openNew()
    editor.rename('우리 집')
    await vi.runAllTimersAsync()
    expect(library.items).toHaveLength(0)

    editor.saveRoom(livingRoom)
    expect(editor.saveState).toBe('saving')
    await vi.runAllTimersAsync()
    expect(editor.saveState).toBe('saved')
    await library.load()
    expect(library.recent).toMatchObject({
      name: '우리 집',
      pages: [{ rooms: [{ name: '거실', x: 0 }] }],
    })
  })

  it('저장에 실패해도 배치를 유지하고 다시 저장할 수 있다', async () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    const setItem = vi.spyOn(localStorage, 'setItem').mockImplementation(() => {
      throw new Error('quota')
    })
    editor.saveRoom(livingRoom)
    await vi.runAllTimersAsync()
    expect(editor.saveState).toBe('failed')
    expect(editor.rooms).toHaveLength(1)

    setItem.mockRestore()
    await editor.save()
    expect(editor.saveState).toBe('saved')
  })

  it('드래그 한 번은 실행 취소 한 번으로 되돌아간다', () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    editor.addFurniture(sofa)
    const { id, x, z } = editor.selected!
    editor.checkpoint()
    editor.dragFurniture(id, 1500, 1000)
    editor.dragFurniture(id, 1700, 1200)
    expect(editor.selected).toMatchObject({ x: 1700, z: 1200 })
    editor.undo()
    expect(editor.selected).toMatchObject({ x, z })
    editor.redo()
    expect(editor.selected).toMatchObject({ x: 1700, z: 1200 })
  })

  it('평면도에서 방을 옮기면 안의 가구가 따라가고 한 번에 되돌아간다', () => {
    const editor = useLayoutEditorStore()
    const floorPlan = { imageId: 'image', width: 12000, depth: 9000 }
    const room = { id: 'a', name: '거실', width: 4000, depth: 3000, height: 2300, openings: [] }
    const other = { ...room, id: 'b', name: '침실', x: 1000, z: 5000 }
    editor.openNew()
    editor.applyFloorPlan({ floorPlan, rooms: [{ ...room, x: 1000, z: 800 }, other] })
    editor.focusedRoomId = 'b'
    editor.addFurniture(sofa)
    editor.focusedRoomId = 'a'
    editor.addFurniture(sofa)
    const { x, z } = editor.selected!

    editor.applyFloorPlan({ floorPlan, rooms: [{ ...room, x: 1500, z: 1000 }] })
    expect(editor.furniture).toHaveLength(1)
    expect(editor.selected).toMatchObject({ x: x + 500, z: z + 200 })
    editor.undo()
    expect(editor.furniture).toHaveLength(2)
    expect(editor.selected).toMatchObject({ x, z })
    editor.undo()
    editor.undo()
    editor.undo()
    expect(editor.page).toMatchObject({ rooms: [] })
    expect(editor.page?.floorPlan).toBeUndefined()
  })

  it('앞 방의 크기를 바꾸면 뒤 방과 그 안의 가구가 같이 움직인다', () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    editor.saveRoom({ ...livingRoom, name: '침실' })
    editor.focusedRoomId = editor.rooms[1]!.id
    editor.addFurniture(sofa)
    const before = editor.selected!.x
    editor.saveRoom({ ...livingRoom, width: 4500 }, editor.rooms[0]!.id)
    expect(editor.rooms[1]!.x).toBe(4620)
    expect(editor.selected!.x).toBe(before + 500)
    editor.removeRoom(editor.rooms[1]!.id)
    expect(editor.furniture).toHaveLength(0)
  })
})

describe('페이지', () => {
  function openHouse() {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    editor.addFurniture(sofa)
    return editor
  }

  it('새 페이지는 집 구조를 이어 쓰고 가구만 비운다', () => {
    const editor = openHouse()
    const first = editor.page!
    editor.addPage()
    expect(editor.page).toMatchObject({ name: '페이지 2', furniture: [], rooms: first.rooms })
    expect(editor.selected).toBeUndefined()
  })

  it('복제한 페이지를 바꿔도 원래 페이지는 그대로다', () => {
    const editor = openHouse()
    const first = editor.page!
    editor.duplicatePage(first.id)
    editor.setWallpaper('sky')
    editor.select(editor.furniture[0]!.id)
    editor.removeSelected()
    expect(editor.page).toMatchObject({ name: '페이지 1 복사본', wallpaper: 'sky', furniture: [] })
    expect(editor.pages[0]).toEqual(first)
  })

  it('다른 페이지를 보고 있어도 실행 취소하면 작업한 페이지로 돌아간다', () => {
    const editor = openHouse()
    editor.addPage()
    const second = editor.page!.id
    editor.setWallpaper('sand')
    editor.openPage(editor.pages[0]!.id)
    editor.undo()
    expect(editor.page).toMatchObject({ id: second, wallpaper: 'ivory' })
    editor.undo()
    expect(editor.pages).toHaveLength(1)
  })

  it('마지막 한 페이지는 지울 수 없다', () => {
    const editor = openHouse()
    editor.addPage()
    editor.removePage(editor.page!.id)
    expect(editor.page?.name).toBe('페이지 1')
    editor.removePage(editor.page!.id)
    expect(editor.pages).toHaveLength(1)
  })

  it('페이지가 생기기 전에 저장한 작업은 첫 페이지로 열린다', async () => {
    const { rooms, furniture } = openHouse().page!
    const old = { id: 'old', name: '예전 집', createdAt: '', updatedAt: '', rooms, furniture }
    localStorage.setItem('naisa:workspaces:v1', JSON.stringify([old]))
    const library = useWorkspaceStore()
    await library.load()
    expect(library.items[0]).toMatchObject({
      name: '예전 집',
      pages: [{ name: '페이지 1', wallpaper: 'ivory', rooms, furniture }],
    })
    expect(library.items[0]).not.toHaveProperty('rooms')
  })
})

describe('버전 기록', () => {
  it('지난 버전은 볼 수만 있고, 복원하면 지금 작업도 버전으로 남는다', async () => {
    const editor = useLayoutEditorStore()
    const versions = useVersionStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    await editor.saveVersion('빈 집')
    editor.addFurniture(sofa)
    editor.setWallpaper('blush')

    editor.showVersion(versions.items[0])
    expect(editor.furniture).toHaveLength(0)
    editor.addFurniture(sofa)
    editor.setWallpaper('sky')
    editor.addPage()
    editor.undo()
    expect(editor.pages).toEqual(saved[0]!.pages)
    editor.showVersion(undefined)
    expect(editor.page).toMatchObject({ wallpaper: 'blush', furniture: [{ kind: 'sofa' }] })

    await editor.restoreVersion(versions.items[0]!)
    expect(editor.preview).toBeUndefined()
    expect(editor.page).toMatchObject({ wallpaper: 'ivory', furniture: [] })
    expect(versions.items).toHaveLength(2)
    expect(versions.items[0]).toMatchObject({ name: '', pages: [{ wallpaper: 'blush' }] })
    editor.undo()
    expect(editor.page?.wallpaper).toBe('blush')
  })

  it('저장된 작업을 다시 열어 고치면 고치기 전 상태를 한 번만 남긴다', async () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    await vi.advanceTimersByTimeAsync(1000)
    expect(saved).toHaveLength(0)

    editor.open(editor.workspace!)
    editor.setWallpaper('sky')
    editor.setWallpaper('sand')
    await vi.advanceTimersByTimeAsync(1000)
    expect(saved).toMatchObject([{ name: '', pages: [{ wallpaper: 'ivory' }] }])

    await vi.advanceTimersByTimeAsync(30 * 60 * 1000)
    editor.setWallpaper('white')
    await vi.advanceTimersByTimeAsync(1000)
    expect(saved).toHaveLength(2)
  })
})
