import { defineStore } from 'pinia'
import { computed, ref, shallowRef } from 'vue'

import {
  type CatalogItem,
  createPage,
  createSamplePlan,
  findPlacementIssues,
  findRoomAt,
  type Furniture,
  keepInRoom,
  nextPageName,
  type Page,
  PAGE_NAME_MAX,
  type Rotation,
  snapPosition,
  useVersionStore,
  useWorkspaceStore,
  type Wallpaper,
  type Workspace,
  type WorkspaceVersion,
} from '@/entities/workspace'

import { arrangeRooms, followRooms, type RoomInput, toRoom } from '../lib/rooms'

/** 실행 취소 지점. 어느 페이지에서 한 작업인지도 기억한다. */
interface Snapshot {
  pages: Page[]
  pageId: string
}
export type ViewMode = '2d' | '3d'
export type SaveState = 'empty' | 'saved' | 'saving' | 'failed'

const SAVE_DELAY = 400
const HISTORY_LIMIT = 50
/** 계속 작업하는 동안 자동 버전을 남기는 간격 */
const VERSION_INTERVAL = 30 * 60 * 1000

/**
 * 열려 있는 워크스페이스의 편집 상태. 패널이나 2D·3D를 바꿔도 유지된다.
 * 지난 버전을 보는 동안(preview)에는 그 버전의 페이지가 보이고 아무것도 바뀌지 않는다.
 * 배치 데이터는 항상 새 객체로 바꾸므로 실행 취소 기록은 참조만 보관한다.
 */
export const useLayoutEditorStore = defineStore('layout-editor', () => {
  const library = useWorkspaceStore()
  const versions = useVersionStore()

  const workspace = shallowRef<Workspace>()
  const pageId = ref('')
  const preview = shallowRef<WorkspaceVersion>()
  const selectedId = ref<string>()
  const focusedRoomId = ref('')
  const mode = ref<ViewMode>('3d')
  const saveState = ref<SaveState>('empty')
  const past = shallowRef<Snapshot[]>([])
  const future = shallowRef<Snapshot[]>([])
  let timer: ReturnType<typeof setTimeout> | undefined
  /** 이번에 처음 고치기 전의 상태. 지난 작업을 버전으로 남기는 데 쓴다. */
  let opened: Workspace | undefined
  let versionedAt = 0

  const pages = computed(() => (preview.value ?? workspace.value)?.pages ?? [])
  const page = computed(() => pages.value.find(({ id }) => id === pageId.value) ?? pages.value[0])
  const rooms = computed(() => page.value?.rooms ?? [])
  const furniture = computed(() => page.value?.furniture ?? [])
  const selected = computed(() => furniture.value.find(({ id }) => id === selectedId.value))
  const issues = computed(() =>
    rooms.value.length
      ? findPlacementIssues({ rooms: rooms.value, furniture: furniture.value })
      : new Map<string, never>(),
  )
  const canUndo = computed(() => !preview.value && past.value.length > 0)
  const canRedo = computed(() => !preview.value && future.value.length > 0)

  function reset(next: Workspace, state: SaveState) {
    clearTimeout(timer)
    workspace.value = next
    preview.value = undefined
    pageId.value = next.pages[0]?.id ?? ''
    opened = undefined
    versionedAt = Date.now()
    selectedId.value = undefined
    focusedRoomId.value = ''
    mode.value = '3d'
    saveState.value = state
    past.value = []
    future.value = []
    void versions.load(next.id)
  }

  function open(target: Workspace) {
    reset(target, 'saved')
    opened = target
  }

  /** 첫 방을 만들기 전까지는 저장하지 않아 빈 작업이 보관함에 쌓이지 않는다. */
  function openNew() {
    const now = new Date().toISOString()
    reset(
      {
        id: crypto.randomUUID(),
        name: '새 워크스페이스',
        createdAt: now,
        updatedAt: now,
        pages: [createPage('페이지 1')],
      },
      'empty',
    )
  }

  /** 자동 버전은 보조 기록이라 실패해도 편집과 저장을 막지 않는다. */
  const recordQuietly = (target: Workspace) => void versions.record(target).catch(() => undefined)

  async function save() {
    clearTimeout(timer)
    timer = undefined
    const target = workspace.value
    if (!target || saveState.value === 'empty') return
    try {
      await library.save(target)
      if (workspace.value === target) saveState.value = 'saved'
      if (Date.now() - versionedAt >= VERSION_INTERVAL) {
        versionedAt = Date.now()
        recordQuietly(target)
      }
    } catch {
      saveState.value = 'failed'
    }
  }

  function update(change: Partial<Workspace>) {
    if (!workspace.value || preview.value) return
    if (opened) {
      recordQuietly(opened)
      opened = undefined
    }
    workspace.value = { ...workspace.value, ...change, updatedAt: new Date().toISOString() }
    const isEmpty = workspace.value.pages.every((item) => !item.rooms.length)
    if (isEmpty && saveState.value === 'empty') return
    saveState.value = 'saving'
    clearTimeout(timer)
    timer = setTimeout(() => void save(), SAVE_DELAY)
  }

  const replacePage = (id: string | undefined, change: Partial<Page>) =>
    update({
      pages: pages.value.map((item) => (item.id === id ? { ...item, ...change } : item)),
    })
  const apply = (change: Partial<Page>) => replacePage(page.value?.id, change)

  const snapshot = (): Snapshot => ({ pages: pages.value, pageId: page.value?.id ?? '' })

  /** 지금 상태를 실행 취소 지점으로 남긴다. 드래그는 시작할 때 한 번만 부른다. */
  function checkpoint() {
    if (preview.value) return
    past.value = [...past.value, snapshot()].slice(-HISTORY_LIMIT)
    future.value = []
  }

  function commit(change: Partial<Page>) {
    checkpoint()
    apply(change)
  }

  /** 지금 페이지에 없는 가구·방은 선택을 푼다. */
  function dropMissing() {
    if (!selected.value) selectedId.value = undefined
    if (!rooms.value.some(({ id }) => id === focusedRoomId.value)) focusedRoomId.value = ''
  }

  function travel(from: typeof past, to: typeof past) {
    const target = from.value.at(-1)
    if (!target || preview.value) return
    from.value = from.value.slice(0, -1)
    to.value = [...to.value, snapshot()]
    update({ pages: target.pages })
    pageId.value = target.pageId
    dropMissing()
  }
  const undo = () => travel(past, future)
  const redo = () => travel(future, past)

  const rename = (name: string) => name.trim() && update({ name: name.trim() })
  const select = (id?: string) => (selectedId.value = id)

  function openPage(id: string) {
    pageId.value = id
    dropMissing()
  }

  /** 지금 페이지 바로 뒤에 넣고 연다. */
  function insertPage(next: Page) {
    if (preview.value) return
    checkpoint()
    const index = pages.value.findIndex(({ id }) => id === page.value?.id) + 1
    update({ pages: [...pages.value.slice(0, index), next, ...pages.value.slice(index)] })
    openPage(next.id)
  }
  /** 같은 집이므로 방 구조와 벽지는 이어 쓰고 가구만 비운다. */
  const addPage = () =>
    insertPage(createPage(nextPageName(pages.value), { ...page.value, furniture: [] }))

  function duplicatePage(id: string) {
    const source = pages.value.find((item) => item.id === id)
    if (source) insertPage(createPage(`${source.name.slice(0, PAGE_NAME_MAX - 4)} 복사본`, source))
  }
  function renamePage(id: string, name: string) {
    const next = name.trim().slice(0, PAGE_NAME_MAX)
    if (!next || pages.value.some((item) => item.id === id && item.name === next)) return
    checkpoint()
    replacePage(id, { name: next })
  }
  function removePage(id: string) {
    if (preview.value || pages.value.length < 2) return
    const index = pages.value.findIndex((item) => item.id === id)
    checkpoint()
    update({ pages: pages.value.filter((item) => item.id !== id) })
    if (pageId.value === id) openPage(pages.value[Math.max(0, index - 1)]!.id)
  }

  const setWallpaper = (wallpaper: Wallpaper) => {
    if (wallpaper !== page.value?.wallpaper) commit({ wallpaper })
  }

  /** 지난 버전을 읽기 전용으로 연다. 비우면 지금 작업으로 돌아온다. */
  function showVersion(version?: WorkspaceVersion) {
    preview.value = version
    dropMissing()
  }
  async function saveVersion(name: string) {
    if (!workspace.value) return
    await versions.record(workspace.value, name)
    versionedAt = Date.now()
  }
  /** 지금 작업을 먼저 버전으로 남겨서, 복원한 뒤에도 돌아올 수 있다. */
  async function restoreVersion(version: WorkspaceVersion) {
    if (!workspace.value) return
    const target = workspace.value
    await versions.record(target)
    if (workspace.value !== target) return
    preview.value = undefined
    checkpoint()
    update({ pages: version.pages })
    dropMissing()
  }

  function saveRoom(input: RoomInput, id?: string) {
    const previous = rooms.value.find((room) => room.id === id)
    const room = toRoom(input, previous)
    const next = previous
      ? rooms.value.map((item) => (item.id === id ? room : item))
      : [...rooms.value, room]
    commit(arrangeRooms(rooms.value, next, furniture.value))
  }

  /** 방 안에 있던 가구도 같이 지운다. */
  function removeRoom(id: string) {
    const next = rooms.value.filter((room) => room.id !== id)
    commit(arrangeRooms(rooms.value, next, furniture.value))
    dropMissing()
  }

  const startWithSample = () => commit(createSamplePlan())

  /** 평면도 이미지에서 그린 구조를 그 자리 그대로 반영한다. */
  function applyFloorPlan(next: Required<Pick<Page, 'rooms' | 'floorPlan'>>) {
    checkpoint()
    apply({ ...next, furniture: followRooms(rooms.value, next.rooms, furniture.value) })
    dropMissing()
  }

  function addFurniture({ kind, name, width, depth, height }: CatalogItem) {
    const room =
      rooms.value.find(({ id }) => id === focusedRoomId.value) ??
      (selected.value && findRoomAt(selected.value, rooms.value)) ??
      rooms.value[0]
    if (!room || preview.value) return
    const item: Furniture = {
      id: crypto.randomUUID(),
      number: Math.max(0, ...furniture.value.map(({ number }) => number)) + 1,
      kind,
      name,
      status: 'OWNED',
      width,
      depth,
      height,
      x: room.x + room.width / 2,
      z: room.z + room.depth / 2,
      rotation: 0,
    }
    commit({ furniture: [...furniture.value, item] })
    selectedId.value = item.id
  }

  const replaceFurniture = (id: string, change: Partial<Furniture>) =>
    furniture.value.map((item) => (item.id === id ? { ...item, ...change } : item))

  const updateFurniture = (
    id: string,
    change: Partial<Pick<Furniture, 'name' | 'status' | 'width' | 'depth' | 'height'>>,
  ) => commit({ furniture: replaceFurniture(id, change) })

  /** 드래그 중 이동. checkpoint()를 먼저 부른다. */
  function dragFurniture(id: string, x: number, z: number) {
    const item = furniture.value.find((entry) => entry.id === id)
    if (!item) return
    const position = snapPosition({ ...item, x, z }, rooms.value)
    if (position.x === item.x && position.z === item.z) return
    apply({ furniture: replaceFurniture(id, position) })
  }

  function nudgeSelected(dx: number, dz: number) {
    const item = selected.value
    if (item) commit({ furniture: replaceFurniture(item.id, { x: item.x + dx, z: item.z + dz }) })
  }

  function rotateSelected() {
    const item = selected.value
    if (!item) return
    const turned = { ...item, rotation: ((item.rotation + 90) % 360) as Rotation }
    commit({
      furniture: replaceFurniture(item.id, { ...turned, ...keepInRoom(turned, rooms.value) }),
    })
  }

  function removeSelected() {
    if (!selected.value) return
    commit({ furniture: furniture.value.filter(({ id }) => id !== selectedId.value) })
    selectedId.value = undefined
  }

  /** 화면을 떠날 때 기다리던 저장을 바로 끝낸다. */
  const flush = () => (timer === undefined ? Promise.resolve() : save())

  return {
    workspace,
    pages,
    page,
    preview,
    rooms,
    furniture,
    selectedId,
    selected,
    issues,
    focusedRoomId,
    mode,
    saveState,
    canUndo,
    canRedo,
    open,
    openNew,
    save,
    flush,
    checkpoint,
    undo,
    redo,
    rename,
    select,
    openPage,
    addPage,
    duplicatePage,
    renamePage,
    removePage,
    setWallpaper,
    showVersion,
    saveVersion,
    restoreVersion,
    saveRoom,
    removeRoom,
    startWithSample,
    applyFloorPlan,
    addFurniture,
    updateFurniture,
    dragFurniture,
    nudgeSelected,
    rotateSelected,
    removeSelected,
  }
})
