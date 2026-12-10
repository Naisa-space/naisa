import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { FURNITURE_CATALOG, useWorkspaceStore } from '@/entities/workspace'

import type { RoomInput } from '../lib/rooms'
import { useLayoutEditorStore } from './layoutEditorStore'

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
    expect(library.recent).toMatchObject({ name: '우리 집', rooms: [{ name: '거실', x: 0 }] })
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
