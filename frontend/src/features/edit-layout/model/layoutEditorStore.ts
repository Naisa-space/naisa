import { defineStore } from 'pinia'
import { computed, ref, shallowRef } from 'vue'

import {
  type CatalogItem,
  createSamplePlan,
  findPlacementIssues,
  findRoomAt,
  type Furniture,
  keepInRoom,
  type Rotation,
  snapPosition,
  useWorkspaceStore,
  type Workspace,
} from '@/entities/workspace'

import { arrangeRooms, followRooms, type RoomInput, toRoom } from '../lib/rooms'

type Plan = Pick<Workspace, 'rooms' | 'furniture' | 'floorPlan'>
export type ViewMode = '2d' | '3d'
export type SaveState = 'empty' | 'saved' | 'saving' | 'failed'

const SAVE_DELAY = 400
const HISTORY_LIMIT = 50

/**
 * 열려 있는 워크스페이스의 편집 상태. 패널이나 2D·3D를 바꿔도 유지된다.
 * 배치 데이터는 항상 새 객체로 바꾸므로 실행 취소 기록은 참조만 보관한다.
 */
export const useLayoutEditorStore = defineStore('layout-editor', () => {
  const library = useWorkspaceStore()

  const workspace = shallowRef<Workspace>()
  const selectedId = ref<string>()
  const focusedRoomId = ref('')
  const mode = ref<ViewMode>('3d')
  const saveState = ref<SaveState>('empty')
  const past = shallowRef<Plan[]>([])
  const future = shallowRef<Plan[]>([])
  let timer: ReturnType<typeof setTimeout> | undefined

  const rooms = computed(() => workspace.value?.rooms ?? [])
  const furniture = computed(() => workspace.value?.furniture ?? [])
  const selected = computed(() => furniture.value.find(({ id }) => id === selectedId.value))
  const issues = computed(() =>
    rooms.value.length
      ? findPlacementIssues({ rooms: rooms.value, furniture: furniture.value })
      : new Map<string, never>(),
  )
  const canUndo = computed(() => past.value.length > 0)
  const canRedo = computed(() => future.value.length > 0)

  function reset(next: Workspace, state: SaveState) {
    clearTimeout(timer)
    workspace.value = next
    selectedId.value = undefined
    focusedRoomId.value = ''
    mode.value = '3d'
    saveState.value = state
    past.value = []
    future.value = []
  }

  const open = (target: Workspace) => reset(target, 'saved')

  /** 첫 방을 만들기 전까지는 저장하지 않아 빈 작업이 보관함에 쌓이지 않는다. */
  function openNew() {
    const now = new Date().toISOString()
    reset(
      {
        id: crypto.randomUUID(),
        name: '새 워크스페이스',
        createdAt: now,
        updatedAt: now,
        rooms: [],
        furniture: [],
      },
      'empty',
    )
  }

  async function save() {
    clearTimeout(timer)
    timer = undefined
    const target = workspace.value
    if (!target || saveState.value === 'empty') return
    try {
      await library.save(target)
      if (workspace.value === target) saveState.value = 'saved'
    } catch {
      saveState.value = 'failed'
    }
  }

  function apply(change: Partial<Workspace>) {
    if (!workspace.value) return
    workspace.value = { ...workspace.value, ...change, updatedAt: new Date().toISOString() }
    if (!workspace.value.rooms.length && saveState.value === 'empty') return
    saveState.value = 'saving'
    clearTimeout(timer)
    timer = setTimeout(() => void save(), SAVE_DELAY)
  }

  const snapshot = (): Plan => ({
    rooms: rooms.value,
    furniture: furniture.value,
    floorPlan: workspace.value?.floorPlan,
  })

  /** 지금 상태를 실행 취소 지점으로 남긴다. 드래그는 시작할 때 한 번만 부른다. */
  function checkpoint() {
    past.value = [...past.value, snapshot()].slice(-HISTORY_LIMIT)
    future.value = []
  }

  function commit(change: Partial<Plan>) {
    checkpoint()
    apply(change)
  }

  function travel(from: typeof past, to: typeof past) {
    const target = from.value.at(-1)
    if (!target) return
    from.value = from.value.slice(0, -1)
    to.value = [...to.value, snapshot()]
    apply(target)
    if (!selected.value) selectedId.value = undefined
    if (!target.rooms.some(({ id }) => id === focusedRoomId.value)) focusedRoomId.value = ''
  }
  const undo = () => travel(past, future)
  const redo = () => travel(future, past)

  const rename = (name: string) => name.trim() && apply({ name: name.trim() })
  const select = (id?: string) => (selectedId.value = id)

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
    if (focusedRoomId.value === id) focusedRoomId.value = ''
    if (!selected.value) selectedId.value = undefined
  }

  const startWithSample = () => commit(createSamplePlan())

  /** 평면도 이미지에서 그린 구조를 그 자리 그대로 반영한다. */
  function applyFloorPlan(next: Required<Pick<Workspace, 'name' | 'rooms' | 'floorPlan'>>) {
    checkpoint()
    apply({ ...next, furniture: followRooms(rooms.value, next.rooms, furniture.value) })
    if (!selected.value) selectedId.value = undefined
    if (!next.rooms.some(({ id }) => id === focusedRoomId.value)) focusedRoomId.value = ''
  }

  function addFurniture({ kind, name, width, depth, height }: CatalogItem) {
    const room =
      rooms.value.find(({ id }) => id === focusedRoomId.value) ??
      (selected.value && findRoomAt(selected.value, rooms.value)) ??
      rooms.value[0]
    if (!room) return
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
