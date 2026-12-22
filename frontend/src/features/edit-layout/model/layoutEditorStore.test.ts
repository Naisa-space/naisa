import { readFileSync } from 'node:fs'

import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  createPage,
  createSamplePlan,
  FURNITURE_CATALOG,
  type Page,
  roomTypeOf,
  type SharedWorkspace,
  useVersionStore,
  useWorkspaceStore,
  type WorkspaceVersion,
} from '@/entities/workspace'

import type { ClientMessage, SocketHandlers } from '@/entities/workspace/api/workspaceSocket'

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

/** 서버에 남긴 버전. 서버는 받은 페이지가 아니라 자기 배치를 남기므로 이름만 기록한다. */
const server = vi.hoisted(() => ({ names: [] as string[] }))
vi.mock('@/entities/workspace/api/versionApi', () => ({
  fetchServerVersions: async () => [],
  fetchServerVersion: async (_: string, id: string) => {
    if (id === 'missing') throw new Error('버전을 받지 못했습니다.')
  },
  saveServerVersion: async (workspaceId: string, name = '') => {
    server.names.push(name)
    return { id: String(server.names.length), workspaceId, name, createdAt: '', pageCount: 1 }
  },
}))

const socket = vi.hoisted(() => ({
  handlers: undefined as SocketHandlers | undefined,
  sent: [] as ClientMessage[],
}))
vi.mock('@/entities/workspace/api/workspaceSocket', () => ({
  openWorkspaceSocket: (_: string, handlers: SocketHandlers) => {
    socket.handlers = handlers
    return { send: (message: ClientMessage) => socket.sent.push(message), close: () => undefined }
  },
}))

const images = vi.hoisted(() => ({
  reupload: vi.fn<(workspaceId: string, imageIds: string[]) => Promise<void>>(
    async () => undefined,
  ),
}))
vi.mock('@/entities/workspace', async (original) => ({
  ...(await original<typeof import('@/entities/workspace')>()),
  reuploadFloorPlanImages: images.reupload,
  renameSharedWorkspace: async (target: SharedWorkspace, name: string) => ({ ...target, name }),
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
  server.names = []
  socket.sent = []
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
  it('사진으로 넣은 가구는 실물 색을 함께 남긴다', () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    editor.addFurniture({ ...sofa, width: 1900, tone: 'darkwood' })
    editor.addFurniture(sofa)
    expect(editor.furniture[0]).toMatchObject({ kind: 'sofa', width: 1900, tone: 'darkwood' })
    expect(editor.furniture[1]).not.toHaveProperty('tone')
  })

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

  it('방 이름만 바꾸고, 빈 이름은 무시하며 실행 취소로 되돌아간다', () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    const [room] = editor.rooms
    editor.renameRoom(room!.id, '  아이 방  ')
    // 원래 이름에서 번호를 뗀 종류를 남겨 새 이름 옆에 보여 준다.
    expect(editor.rooms[0]).toMatchObject({
      name: '아이 방',
      type: roomTypeOf(room!.name),
      x: room!.x,
      width: room!.width,
    })
    editor.renameRoom(room!.id, '   ')
    expect(editor.rooms[0]!.name).toBe('아이 방')
    editor.undo()
    expect(editor.rooms[0]!.name).toBe(room!.name)
  })

  it('끄는 가구가 벽에 붙으면 기준선을 내고, 끌기를 마치면 지운다', () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    editor.addFurniture(sofa)
    const room = editor.rooms[0]!
    const { id, width, depth } = editor.selected!
    editor.checkpoint()
    // 왼쪽 벽에서 120mm 떨어진 자리로 끌면 벽에 딱 붙는다.
    editor.dragFurniture(id, room.x + width / 2 + 120, room.z + depth / 2 + 1000)
    expect(editor.selected!.x).toBe(room.x + width / 2)
    expect(editor.snapGuides).toContainEqual(
      expect.objectContaining({ axis: 'x', at: room.x, target: 'wall' }),
    )
    editor.endDrag()
    expect(editor.snapGuides).toEqual([])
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

  it('콘센트는 벽 안쪽에 맞춰 넣고, 방 크기를 바꿔도 남으며 실행 취소로 되돌아간다', () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    const id = editor.rooms[0]!.id

    editor.setOutlets(id, [
      { wall: 'north', offset: 99999 },
      { wall: 'west', offset: -10 },
    ])
    expect(editor.rooms[0]!.outlets).toEqual([
      { wall: 'north', offset: livingRoom.width },
      { wall: 'west', offset: 0 },
    ])
    expect(editor.living.checksPower).toBe(true)

    editor.saveRoom({ ...livingRoom, width: 3000 }, id)
    expect(editor.rooms[0]!.outlets).toEqual([
      { wall: 'north', offset: 3000 },
      { wall: 'west', offset: 0 },
    ])

    editor.undo()
    editor.undo()
    expect(editor.rooms[0]!.outlets).toBeUndefined()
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

describe('채광', () => {
  function openHouse() {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    return editor
  }

  it('처음 켜면 한국 시간으로 오늘 오후 2시, 서울에서 3D로 본다', () => {
    // UTC 12월 20일 16시 = 한국 12월 21일 01시
    vi.setSystemTime(new Date('2026-12-20T16:00:00Z'))
    const editor = openHouse()
    editor.mode = '2d'
    editor.toggleSunlight()
    expect(editor.sunlight).toEqual({ day: '2026-12-21', minutes: 840, regionId: 'seoul' })
    expect(editor.mode).toBe('3d')
    // 동지 오후 2시의 서울: 해는 남남서쪽 낮은 곳
    expect(editor.sun!.azimuth).toBeGreaterThan(200)
    expect(editor.sun!.azimuth).toBeLessThan(220)
    expect(editor.sun!.altitude).toBeGreaterThan(20)
    expect(editor.sun!.altitude).toBeLessThan(28)
    editor.toggleSunlight()
    expect(editor.sun).toBeUndefined()
  })

  it('북쪽 방향을 돌리면 도면 위 해의 방향도 같이 돈다', () => {
    const editor = openHouse()
    editor.toggleSunlight()
    editor.setSunlight({ day: '2026-06-21', minutes: 12 * 60 + 30 })
    const before = editor.sun!.plan.azimuth
    editor.setNorth(-90)
    expect(editor.page!.north).toBe(270)
    expect(editor.sun!.plan.azimuth).toBeCloseTo((before + 270) % 360)
  })

  it('밤에는 해가 지평선 아래에 있고 지역을 바꾸면 일출이 달라진다', () => {
    const editor = openHouse()
    editor.toggleSunlight()
    editor.setSunlight({ day: '2026-06-21', minutes: 22 * 60 })
    expect(editor.sun!.altitude).toBeLessThan(0)
    const seoul = editor.sun!.times!.sunrise
    editor.setSunlight({ regionId: 'busan' })
    expect(editor.sun!.region.name).toBe('부산')
    expect(editor.sun!.times!.sunrise).toBeLessThan(seoul)
  })

  it('북쪽 방향은 실행 취소할 수 있는 페이지 변경이다', () => {
    const editor = openHouse()
    editor.setNorth(30)
    expect(editor.page!.north).toBe(30)
    editor.undo()
    expect(editor.page!.north).toBeUndefined()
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

    editor.showVersion(versions.items[0])
    await editor.restoreVersion(editor.preview!)
    expect(editor.preview).toBeUndefined()
    expect(editor.page).toMatchObject({ wallpaper: 'ivory', furniture: [] })
    expect(versions.items).toHaveLength(2)
    expect(versions.items[0]).toMatchObject({ name: '', pages: [{ wallpaper: 'blush' }] })
    editor.undo()
    expect(editor.page?.wallpaper).toBe('blush')
  })

  it('복원을 기다리는 동안 미리보기를 닫고 새로 편집하면 복원하지 않는다', async () => {
    const editor = useLayoutEditorStore()
    const versions = useVersionStore()
    editor.openNew()
    editor.saveRoom(livingRoom)
    await editor.saveVersion('처음')
    editor.setWallpaper('blush')

    editor.showVersion(versions.items[0])
    const restoring = editor.restoreVersion(editor.preview!)
    editor.showVersion(undefined)
    editor.setWallpaper('sky')
    await restoring
    expect(editor.page?.wallpaper).toBe('sky')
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

describe('함께 편집', () => {
  const project: SharedWorkspace = {
    id: 7,
    workspaceId: 7,
    name: '성수동 집',
    moveDate: '2027-01-10',
    address: null,
    role: 'OWNER',
    owner: { id: 1, displayName: '나' },
    participantCount: 1,
    createdAt: '2026-12-11T00:00:00',
    updatedAt: '2026-12-11T00:00:00',
  }
  const home = createPage('페이지 1', createSamplePlan())

  async function join(role: SharedWorkspace['role'] = 'EDITOR') {
    const editor = useLayoutEditorStore()
    const opened = editor.openShared({ ...project, role })
    socket.handlers!.message({
      type: 'init',
      connectionId: 'me',
      seq: 0,
      role,
      pages: [home],
      name: project.name,
    })
    await opened
    return editor
  }

  it('실행 취소는 내 변경만 되돌리고 다른 사람의 변경은 남긴다', async () => {
    const editor = await join()
    const [first, second] = home.furniture
    editor.select(first!.id)
    editor.nudgeSelected(100, 0)
    socket.handlers!.message({
      type: 'edit',
      seq: 1,
      eventId: 'other',
      operations: [
        { type: 'set', target: 'furniture', pageId: home.id, id: second!.id, value: { x: 1 } },
        { type: 'set', target: 'page', pageId: home.id, value: { wallpaper: 'sky' } },
      ],
    })
    expect(editor.furniture[0]!.x).toBe(first!.x + 100)

    editor.undo()
    expect(editor.furniture[0]!.x).toBe(first!.x)
    expect(editor.furniture[1]!.x).toBe(1)
    expect(editor.page!.wallpaper).toBe('sky')

    editor.redo()
    expect(editor.furniture[0]!.x).toBe(first!.x + 100)
  })

  const otherSets = (seq: number, value: Record<string, unknown>) =>
    socket.handlers!.message({
      type: 'edit',
      seq,
      eventId: `other-${seq}`,
      operations: [{ type: 'set', target: 'page', pageId: home.id, value }],
    })
  const confirmMine = (seq: number) => {
    const edit = socket.sent.filter((message) => message.type === 'edit').at(-1)!
    socket.handlers!.message({ ...edit, seq })
  }

  it('내가 바꾼 속성을 다른 사람이 다시 바꾸면 실행 취소로 덮지 않는다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    confirmMine(1)
    otherSets(2, { wallpaper: 'sky' })
    expect(editor.canUndo).toBe(false)
    editor.undo()
    expect(editor.page!.wallpaper).toBe('sky')

    editor.setWallpaper('blush')
    editor.undo()
    expect(editor.page!.wallpaper).toBe('sky')
  })

  it('되돌린 속성을 다른 사람이 바꾸면 다시 실행으로 덮지 않는다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    confirmMine(1)
    editor.undo()
    await vi.advanceTimersByTimeAsync(100)
    confirmMine(2)
    otherSets(3, { wallpaper: 'sky' })
    expect(editor.canRedo).toBe(false)
    editor.redo()
    expect(editor.page!.wallpaper).toBe('sky')
  })

  it('저장을 기다리는 동안 다른 사람이 먼저 바꾼 값은 실행 취소하면 나온다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    otherSets(1, { wallpaper: 'sky' })
    expect(editor.page!.wallpaper).toBe('sand')
    confirmMine(2)
    editor.undo()
    expect(editor.page!.wallpaper).toBe('sky')
  })

  it('연결돼 있어도 저장했다는 답을 받기 전에는 떠날 때 알린다', async () => {
    const editor = await join()
    expect(editor.hasUnsent).toBe(false)
    editor.setWallpaper('sand')
    expect(editor.connection).toBe('online')
    expect(editor.hasUnsent).toBe(true)
    confirmMine(1)
    expect(editor.hasUnsent).toBe(false)
  })

  it('서버로 옮기는 동안에는 편집을 막는다', async () => {
    const editor = useLayoutEditorStore()
    editor.openNew()
    editor.startWithSample()
    const before = editor.pages
    editor.locked = true
    editor.setWallpaper('sky')
    expect(editor.pages).toBe(before)

    const opened = editor.openShared(project, before)
    editor.addPage()
    socket.handlers!.message({
      type: 'init',
      name: '성수동 집',
      connectionId: 'me',
      seq: 0,
      role: 'OWNER',
      pages: [createPage('페이지 1')],
    })
    await opened
    expect(editor.pages).toEqual(before)
    editor.setWallpaper('sky')
    expect(editor.page!.wallpaper).toBe('sky')
  })

  it('서버에 저장하고 이 브라우저의 보관함에는 남기지 않는다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    expect(editor.saveState).toBe('saving')
    await vi.advanceTimersByTimeAsync(1_000)
    const [edit] = socket.sent.filter((message) => message.type === 'edit')
    expect(edit!.operations).toEqual([
      { type: 'set', target: 'page', pageId: home.id, value: { wallpaper: 'sand' } },
    ])
    socket.handlers!.message({ ...edit!, seq: 1 })
    expect(editor.saveState).toBe('saved')
    expect(useWorkspaceStore().items).toEqual([])
  })

  it('버전은 보낸 편집이 서버에 저장된 뒤 서버에 남기고, 이 브라우저에는 남기지 않는다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    const saving = editor.saveVersion('모래색 안')
    await vi.advanceTimersByTimeAsync(1_000)
    expect(server.names).toEqual([])

    const [edit] = socket.sent.filter((message) => message.type === 'edit')
    socket.handlers!.message({ ...edit!, seq: 1 })
    await saving
    // 편집 전 상태는 서버가 자동 버전으로 남기므로 화면은 따로 남기지 않는다.
    expect(server.names).toEqual(['모래색 안'])
    expect(saved).toEqual([])
    expect(useVersionStore().items[0]).toMatchObject({ name: '모래색 안' })
  })

  it('보낸 편집이 저장되지 않으면 버전을 남기지 않는다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    const saving = editor.saveVersion('모래색 안')
    const failed = expect(saving).rejects.toThrow()
    await vi.advanceTimersByTimeAsync(6_000)
    await failed
    expect(server.names).toEqual([])
  })

  it('기다리던 편집을 서버가 거절하면 버전을 남기지 않는다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    const saving = editor.saveVersion('모래색 안')
    const failed = expect(saving).rejects.toThrow()

    const [edit] = socket.sent.filter((message) => message.type === 'edit')
    socket.handlers!.message({ type: 'reject', eventId: edit!.eventId, message: '' })
    await failed
    expect(editor.saveState).toBe('saved')
    expect(server.names).toEqual([])
  })

  it('기다리는 동안 다른 작업을 열면 그 작업에 버전을 남기지 않는다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    const saving = editor.saveVersion('모래색 안')
    const failed = expect(saving).rejects.toThrow()

    editor.openNew()
    await failed
    expect(server.names).toEqual([])
    expect(saved).toEqual([])
  })

  it('편집이 저장된 바로 뒤에 다른 작업을 열어도 그 작업에 버전을 남기지 않는다', async () => {
    const editor = await join()
    editor.setWallpaper('sand')
    const saving = editor.saveVersion('모래색 안')
    const failed = expect(saving).rejects.toThrow()

    const [edit] = socket.sent.filter((message) => message.type === 'edit')
    socket.handlers!.message({ ...edit!, seq: 1 })
    // 대기가 끝난 뒤 버전 저장이 이어지기 전에 끼어든다.
    queueMicrotask(() => editor.openNew())
    await failed
    expect(server.names).toEqual([])
    expect(saved).toEqual([])
  })

  it('이름을 바꿔 저장하면 함께 보는 사람에게 알린다', async () => {
    const editor = await join('OWNER')

    await editor.rename('망원동 집')

    expect(editor.workspace!.name).toBe('망원동 집')
    expect(socket.sent).toContainEqual({ type: 'renamed' })
  })

  it('다른 사람이 이름을 바꾸면 내 화면의 이름도 바뀐다', async () => {
    const editor = await join()

    socket.handlers!.message({ type: 'project', name: '망원동 집' })

    expect(editor.workspace!.name).toBe('망원동 집')
    expect(editor.shared!.name).toBe('망원동 집')
  })

  it('보기 권한이면 아무것도 바꿀 수 없다', async () => {
    const editor = await join('VIEWER')
    editor.setWallpaper('sand')
    editor.addPage()
    editor.addFurniture(sofa)
    editor.removePage(home.id)
    expect(editor.pages).toEqual([home])
    expect(editor.canUndo).toBe(false)
  })

  it('보고 있던 페이지를 다른 사람이 지우면 남은 페이지를 보여 준다', async () => {
    const editor = await join()
    editor.addPage()
    const added = editor.page!
    await vi.advanceTimersByTimeAsync(100)
    const [edit] = socket.sent.filter((message) => message.type === 'edit')
    socket.handlers!.message({ ...edit!, seq: 1 })
    socket.handlers!.message({
      type: 'edit',
      seq: 2,
      eventId: 'other',
      operations: [{ type: 'remove', target: 'page', pageId: added.id }],
    })
    expect(editor.page!.id).toBe(home.id)
  })

  it('올린 페이지가 저장됐다는 답을 받은 뒤에만 옮기기를 마친다', async () => {
    const editor = useLayoutEditorStore()
    const uploaded = vi.fn()
    const opened = editor.openShared(project, [home], uploaded)
    socket.handlers!.message({
      type: 'init',
      name: '성수동 집',
      connectionId: 'me',
      seq: 0,
      role: 'OWNER',
      pages: [createPage('페이지 1')],
    })
    await opened
    expect(uploaded).not.toHaveBeenCalled()
    confirmMine(1)
    expect(uploaded).toHaveBeenCalledOnce()
  })

  it('올린 페이지가 거절되면 경고를 닫고 다른 편집이 저장돼도 옮기기를 마치지 않는다', async () => {
    const editor = useLayoutEditorStore()
    const uploaded = vi.fn()
    const opened = editor.openShared(project, [home], uploaded)
    socket.handlers!.message({
      type: 'init',
      name: '성수동 집',
      connectionId: 'me',
      seq: 0,
      role: 'OWNER',
      pages: [createPage('페이지 1')],
    })
    await opened
    const [upload] = socket.sent.filter((message) => message.type === 'edit')
    socket.handlers!.message({ type: 'reject', eventId: upload!.eventId, message: '' })
    editor.rejected = false
    editor.setWallpaper('sky')
    await vi.advanceTimersByTimeAsync(100)
    confirmMine(1)
    expect(editor.saveState).toBe('saved')
    expect(uploaded).not.toHaveBeenCalled()
  })

  it('처음 연결이 안 되면 편집을 막은 채 화면을 연다', async () => {
    const editor = useLayoutEditorStore()
    const opened = editor.openShared(project)
    socket.handlers!.closed(1006)
    expect(await opened).toBe(true)
    expect(editor.connection).toBe('offline')
    expect(editor.readOnly).toBe(true)
  })

  it('함께 편집할 때 순서만 바꾼 변경은 화면에도 반영하지 않는다', async () => {
    const editor = await join()
    const before = editor.furniture.map(({ id }) => id)
    const version = {
      id: 'v1',
      workspaceId: '7',
      name: '',
      createdAt: '',
      pages: [{ ...home, furniture: [...home.furniture].reverse() }],
    } as never
    editor.showVersion(version)
    void editor.restoreVersion(version)
    await vi.advanceTimersByTimeAsync(100)
    expect(editor.furniture.map(({ id }) => id)).toEqual(before)
    // 복원하기 전 작업은 서버에 자동 버전으로 남긴다.
    expect(server.names).toEqual([''])
  })

  it('다시 올리는 동안 미리보기를 닫으면 버전을 남기지 않고 복원하지 않는다', async () => {
    const editor = await join()
    let finish = () => {}
    images.reupload.mockImplementationOnce(() => new Promise<void>((resolve) => (finish = resolve)))
    const version = {
      id: 'v-old',
      workspaceId: '7',
      name: '',
      createdAt: '',
      pages: [home],
    } as never
    editor.showVersion(version)
    const restoring = editor.restoreVersion(version)
    editor.showVersion(undefined)
    finish()
    await restoring
    expect(server.names).toEqual([])
  })

  it('서버 기록에서 밀려난 버전을 복원해도 그 평면도를 서버에 다시 올린다', async () => {
    const editor = await join()
    images.reupload.mockClear()
    const floorPlan = { imageId: 'pushed-out', width: 8000, depth: 6000 }
    const version = {
      id: 'v-old',
      workspaceId: '7',
      name: '',
      createdAt: '',
      pages: [{ ...home, floorPlan }],
    } as never
    editor.showVersion(version)
    await editor.restoreVersion(version)
    expect(images.reupload).toHaveBeenCalledWith('7', ['pushed-out'])
  })

  it('이 브라우저에만 남은 버전을 복원하면 그 평면도를 서버에 다시 올린 뒤 복원한다', async () => {
    const editor = await join()
    images.reupload.mockClear()
    const floorPlan = { imageId: 'old-plan', width: 8000, depth: 6000 }
    const version = {
      id: 'local-1',
      workspaceId: '7',
      name: '옮기기 전',
      createdAt: '',
      local: true,
      pages: [{ ...home, floorPlan }],
    } as never
    editor.showVersion(version)
    await editor.restoreVersion(version)
    expect(images.reupload).toHaveBeenCalledWith('7', ['old-plan'])
    expect(editor.page!.floorPlan).toEqual(floorPlan)

    // 다시 올리지 못하면 복원하지 않는다. 다른 참여자가 이미지를 받지 못하기 때문이다.
    images.reupload.mockRejectedValueOnce(new Error('offline'))
    const other = { ...(version as object), id: 'local-2', pages: [home] } as never
    editor.showVersion(other)
    await expect(editor.restoreVersion(other)).rejects.toThrow('offline')
    expect(editor.workspace!.pages[0]!.floorPlan).toEqual(floorPlan)
  })

  it('서버에 이미 배치가 있으면 이 브라우저의 페이지로 덮지 않는다', async () => {
    const editor = useLayoutEditorStore()
    const uploaded = vi.fn()
    const opened = editor.openShared(project, [createPage('페이지 1')], uploaded)
    socket.handlers!.message({
      type: 'init',
      name: '성수동 집',
      connectionId: 'me',
      seq: 3,
      role: 'OWNER',
      pages: [home],
    })
    expect(await opened).toBe(true)
    await vi.advanceTimersByTimeAsync(100)
    expect(editor.pages).toEqual([home])
    expect(socket.sent.filter((message) => message.type === 'edit')).toEqual([])
    expect(editor.uploadSkipped).toBe(project.id)
    expect(uploaded).not.toHaveBeenCalled()
  })

  it('이 브라우저의 페이지를 서버로 옮긴다', async () => {
    const editor = useLayoutEditorStore()
    const opened = editor.openShared(project, [home])
    const empty = createPage('페이지 1')
    socket.handlers!.message({
      type: 'init',
      name: '성수동 집',
      connectionId: 'me',
      seq: 0,
      role: 'OWNER',
      pages: [empty],
    })
    expect(await opened).toBe(true)
    expect(editor.pages).toEqual([home])
    await vi.advanceTimersByTimeAsync(100)
    const [edit] = socket.sent.filter((message) => message.type === 'edit')
    expect(edit!.operations.map(({ type }) => type)).toEqual(['insert', 'remove'])
  })

  it('AI 추천을 보는 동안 다른 사람의 변경도 보이고, 적용하면 옮긴 가구만 보낸다', async () => {
    const editor = await join()
    const [first, second] = home.furniture
    editor.showSuggestion({
      pageId: home.id,
      moves: [
        { furnitureId: first!.id, x: first!.x + 300, z: first!.z, rotation: first!.rotation },
      ],
    })
    socket.handlers!.message({
      type: 'edit',
      seq: 1,
      eventId: 'other',
      operations: [
        { type: 'set', target: 'furniture', pageId: home.id, id: second!.id, value: { x: 1 } },
      ],
    })
    expect(editor.furniture[0]!.x).toBe(first!.x + 300)
    expect(editor.furniture[1]!.x).toBe(1)

    socket.sent = []
    editor.applySuggestion()
    await vi.advanceTimersByTimeAsync(100)
    const [edit] = socket.sent.filter((message) => message.type === 'edit')
    expect(edit!.operations).toEqual([
      {
        type: 'set',
        target: 'furniture',
        pageId: home.id,
        id: first!.id,
        value: { x: first!.x + 300 },
      },
    ])
  })

  it('보기 권한이면 AI 추천을 미리보기만 한다', async () => {
    const editor = await join('VIEWER')
    const [first] = home.furniture
    editor.showSuggestion({
      pageId: home.id,
      moves: [
        { furnitureId: first!.id, x: first!.x + 300, z: first!.z, rotation: first!.rotation },
      ],
    })
    editor.applySuggestion()
    expect(editor.suggestion).toBeDefined()
    expect(editor.workspace!.pages[0]!.furniture[0]!.x).toBe(first!.x)
  })
})

describe('AI 배치 추천 미리보기', () => {
  const example = JSON.parse(
    readFileSync(
      new URL(
        '../../../../../backend/src/test/resources/placement-suggestion.json',
        import.meta.url,
      ),
      'utf8',
    ),
  ) as { page: Page; cases: { name: string; suggestion: unknown }[] }
  const suggestionOf = (name: string) =>
    example.cases.find((item) => item.name === name)!.suggestion
  const clearDoor = suggestionOf('문을 막던 소파를 북쪽 벽으로 옮기면 간섭이 사라진다')
  const overlap = suggestionOf('추천대로 두면 겹치는 곳도 양쪽에 보여 준다')
  const sofaOf = (pages: readonly Page[]) => pages[0]!.furniture.find(({ id }) => id === 'sofa')!

  function openExample() {
    const editor = useLayoutEditorStore()
    editor.open({
      id: 'home',
      name: '우리 집',
      createdAt: '2026-12-14T00:00:00Z',
      updatedAt: '2026-12-14T00:00:00Z',
      pages: [structuredClone(example.page)],
    })
    return editor
  }

  it('체험 모드는 편집해도 이 브라우저에 저장하거나 버전을 남기지 않는다', async () => {
    const editor = useLayoutEditorStore()
    editor.openDemo({
      id: 'demo',
      name: '예시 집',
      createdAt: '2026-12-14T00:00:00Z',
      updatedAt: '2026-12-14T00:00:00Z',
      pages: [structuredClone(example.page)],
    })
    const versionsBefore = saved.length
    const sofa = editor.furniture[0]!
    editor.checkpoint()
    editor.dragFurniture(sofa.id, sofa.x + 500, sofa.z)
    editor.endDrag()
    await vi.runAllTimersAsync()

    expect(editor.demo).toBe(true)
    expect(editor.furniture[0]!.x).not.toBe(sofa.x)
    expect(editor.saveState).toBe('saved')
    const library = useWorkspaceStore()
    await library.load()
    expect(library.items.some(({ id }) => id === 'demo')).toBe(false)
    expect(saved.length).toBe(versionsBefore)

    openExample()
    expect(editor.demo).toBe(false)
  })

  it('추천대로 옮긴 배치를 보여 주고 적용하기 전에는 바꾸지 않는다', async () => {
    const editor = openExample()

    expect(editor.showSuggestion(clearDoor)).toBeUndefined()

    expect(sofaOf(editor.pages)).toMatchObject({ x: 2000, z: 600, rotation: 180 })
    expect(sofaOf(editor.workspace!.pages)).toMatchObject({ x: 2000, z: 2500, rotation: 0 })
    expect(editor.suggestionReport).toEqual({
      summary: '소파를 북쪽 벽에 붙여 문 앞을 비워요',
      moved: 1,
      added: 0,
      missing: 0,
      issuesBefore: 1,
      issuesAfter: 0,
    })
    expect(editor.issues.size).toBe(0)
    expect(editor.readOnly).toBe(true)
    editor.setWallpaper('sky')
    expect(editor.page!.wallpaper).toBe('ivory')

    editor.cancelSuggestion()
    expect(sofaOf(editor.pages)).toMatchObject({ x: 2000, z: 2500 })
    expect(editor.issues.size).toBe(1)
    await vi.runAllTimersAsync()
    expect(editor.saveState).toBe('saved')
  })

  it('추천대로 두면 생기는 간섭도 보여 준다', () => {
    const editor = openExample()
    editor.showSuggestion(overlap)
    expect(editor.suggestionReport).toMatchObject({ issuesBefore: 1, issuesAfter: 2 })
    expect([...editor.issues.keys()].sort()).toEqual(['sofa', 'tv'])
  })

  it('적용하면 저장하고 한 번의 실행 취소로 돌아간다', async () => {
    const editor = openExample()
    editor.showSuggestion(clearDoor)

    editor.applySuggestion()

    expect(editor.suggestion).toBeUndefined()
    expect(sofaOf(editor.workspace!.pages)).toMatchObject({ x: 2000, z: 600, rotation: 180 })
    expect(editor.saveState).toBe('saving')
    await vi.runAllTimersAsync()
    expect(editor.saveState).toBe('saved')
    editor.undo()
    expect(sofaOf(editor.pages)).toMatchObject({ x: 2000, z: 2500, rotation: 0 })
  })

  it('남이사에게 맡긴 추천은 새 가구를 미리 보여 주고, 적용하면 한 번에 넣고 실행 취소로 뺀다', () => {
    const editor = openExample()
    const before = editor.pages[0]!.furniture.length
    editor.showSuggestion({
      pageId: editor.pages[0]!.id,
      summary: '협탁을 새로 놓아요',
      moves: [],
      adds: [{ kind: 'nightstand', name: '협탁', width: 450, depth: 400, height: 500, x: 1000, z: 1000, rotation: 0 }],
    })

    expect(editor.suggestionReport).toMatchObject({ moved: 0, added: 1 })
    expect(editor.furniture).toHaveLength(before + 1)
    expect(editor.workspace!.pages[0]!.furniture).toHaveLength(before)

    editor.applySuggestion()
    expect(editor.workspace!.pages[0]!.furniture.at(-1)).toMatchObject({ name: '협탁', status: 'PLANNED' })
    editor.undo()
    expect(editor.workspace!.pages[0]!.furniture).toHaveLength(before)
  })

  it('MIBT 취향을 반영한 추천은 미리보기와 추천안 메모에 취향을 남긴다', () => {
    const editor = openExample()
    editor.showSuggestion({ ...(clearDoor as object), mibt: { name: '내추럴 우드', source: 'PROJECT' } })

    expect(editor.suggestionReport?.mibt).toBe('내추럴 우드')
    editor.saveSuggestionAsPage()

    expect(editor.workspace!.pages[1]!.note).toContain('MIBT 취향 반영: 내추럴 우드')
  })

  it('새 추천안으로 저장하면 원본은 두고 추천 배치로 새 페이지를 만든다', async () => {
    const editor = openExample()
    editor.showSuggestion({ ...(clearDoor as object), topic: '풍수' })

    expect(editor.saveSuggestionAsPage()).toBeUndefined()

    expect(editor.suggestion).toBeUndefined()
    const [original, saved] = editor.workspace!.pages
    expect(sofaOf([original!])).toMatchObject({ x: 2000, z: 2500, rotation: 0 })
    expect(saved!.name).toBe('AI 추천 · 풍수')
    expect(saved!.id).not.toBe(original!.id)
    expect(sofaOf([saved!])).toMatchObject({ x: 2000, z: 600, rotation: 180 })
    expect(saved!.rooms).toEqual(original!.rooms)
    expect(saved!.note).toContain('소파를 북쪽 벽에 붙여 문 앞을 비워요')
    expect(editor.page!.id).toBe(saved!.id)
    await vi.runAllTimersAsync()
    expect(editor.saveState).toBe('saved')

    editor.undo()
    expect(editor.workspace!.pages).toHaveLength(1)
    expect(sofaOf(editor.workspace!.pages)).toMatchObject({ x: 2000, z: 2500 })
  })

  it('추천안 이름이 겹치면 번호를 붙이고 주제가 없으면 배치로 짓는다', () => {
    const editor = openExample()
    editor.showSuggestion({ ...(clearDoor as object), topic: '풍수' })
    editor.saveSuggestionAsPage()
    editor.showSuggestion({ ...(clearDoor as object), topic: '풍수' })
    editor.saveSuggestionAsPage()
    editor.showSuggestion(clearDoor)
    editor.saveSuggestionAsPage()

    expect(editor.workspace!.pages.map(({ name }) => name)).toEqual([
      example.page.name,
      'AI 추천 · 배치',
      'AI 추천 · 풍수 2',
      'AI 추천 · 풍수',
    ])
  })

  it('페이지 한도를 넘으면 추천안을 만들지 않고 이유를 알린다', () => {
    const editor = openExample()
    for (let index = 1; index < 50; index++) editor.addPage()
    editor.openPage('page-1')
    editor.showSuggestion(clearDoor)

    expect(editor.saveSuggestionAsPage()).toMatch(/50개까지/)
    expect(editor.workspace!.pages).toHaveLength(50)
    expect(editor.suggestion).toBeDefined()
  })

  it('보던 추천이 없으면 추천안을 만들지 않는다', () => {
    const editor = openExample()
    editor.showSuggestion(clearDoor)
    editor.cancelSuggestion()
    expect(editor.saveSuggestionAsPage()).toBe('저장할 추천이 없어요.')
  })

  it('읽을 수 없는 추천은 열지 않고 이유를 알린다', () => {
    const editor = openExample()
    expect(editor.showSuggestion({ pageId: 'page-1', moves: [] })).toBe('옮기거나 놓을 가구가 없어요.')
    expect(editor.showSuggestion({ ...(clearDoor as object), pageId: 'gone' })).toBe(
      '추천한 페이지가 없어요.',
    )
    expect(editor.suggestion).toBeUndefined()
  })

  it('옮길 가구가 없는 추천을 적용하면 닫기만 하고 다시 실행 기록을 남긴다', () => {
    const editor = openExample()
    editor.showSuggestion(clearDoor)
    editor.applySuggestion()
    editor.undo()
    expect(editor.canRedo).toBe(true)

    editor.showSuggestion({
      pageId: 'page-1',
      moves: [{ furnitureId: 'sofa', x: 2000, z: 2500, rotation: 0 }],
    })
    expect(editor.suggestionReport?.moved).toBe(0)
    editor.applySuggestion()
    expect(editor.suggestion).toBeUndefined()
    expect(editor.canRedo).toBe(true)
  })

  it('추천을 보다가 다른 페이지로 가면 추천을 닫는다', () => {
    const editor = openExample()
    editor.addPage()
    const other = editor.page!.id
    editor.showSuggestion(clearDoor)
    editor.openPage('page-1')
    expect(editor.suggestion).toBeDefined()
    editor.openPage(other)
    expect(editor.suggestion).toBeUndefined()
  })

  it('패널을 바꾸며 버전 보기를 닫아도 추천은 그대로 둔다', async () => {
    const editor = openExample()
    editor.showSuggestion(clearDoor)
    await editor.showVersion(undefined)
    expect(editor.suggestion).toBeDefined()
  })

  it('서버 버전을 받지 못하면 보던 추천을 그대로 둔다', async () => {
    const editor = openExample()
    editor.showSuggestion(clearDoor)
    await expect(
      editor.showVersion({
        id: 'missing',
        workspaceId: 'home',
        createdAt: '',
        pageCount: 1,
      } as WorkspaceVersion),
    ).rejects.toThrow()
    expect(editor.suggestion).toBeDefined()
  })

  it('지난 버전을 보면 추천을 닫는다', () => {
    const editor = openExample()
    editor.showSuggestion(clearDoor)
    void editor.showVersion({
      id: 'v1',
      workspaceId: 'home',
      createdAt: '2026-12-13T00:00:00Z',
      pageCount: 1,
      pages: [structuredClone(example.page)],
    } as WorkspaceVersion)
    expect(editor.suggestion).toBeUndefined()
    expect(editor.preview).toBeDefined()
  })
})
