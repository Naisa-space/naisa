import { defineStore } from 'pinia'
import { computed, ref, shallowRef, watch } from 'vue'

import {
  appendOperations,
  applyOperations,
  type CatalogItem,
  type ConnectionState,
  createPage,
  createSamplePlan,
  createSyncSession,
  diffPages,
  type EditOperation,
  findLivingIssues,
  findPlacementIssues,
  findRoomAt,
  koreaTime,
  planAzimuth,
  REGIONS,
  regionOf,
  sunPosition,
  sunTimes,
  type Furniture,
  type FurnitureTone,
  keepInRoom,
  type LoadedVersion,
  MAX_PAGES,
  nextPageName,
  type Outlet,
  type Page,
  PAGE_NAME_MAX,
  PAGE_NOTE_MAX,
  reuploadFloorPlanImages,
  type Participant,
  renameSharedWorkspace,
  roomTypeOf,
  type Rotation,
  type SharedWorkspace,
  snapFurniture,
  suggestionPageName,
  type SnapGuide,
  type SyncSession,
  useVersionStore,
  useWorkspaceStore,
  type Wallpaper,
  type Workspace,
  type WorkspaceVersion,
} from '@/entities/workspace'

import { arrangeRooms, followRooms, type RoomInput, toRoom } from '../lib/rooms'
import { type PlacementSuggestion, placeSuggestion, readSuggestion } from '../lib/suggestion'

/** 내가 한 작업 하나. 함께 편집할 때 다른 사람의 변경은 남도록 바뀐 부분만 되돌린다. */
interface Step {
  undo: EditOperation[]
  redo: EditOperation[]
  /** 되돌리거나 다시 실행한 뒤 보여 줄 페이지 */
  pageId: string
}
export type ViewMode = '2d' | '3d'
export type SaveState = 'empty' | 'saved' | 'saving' | 'failed'

const SAVE_DELAY = 400
const HISTORY_LIMIT = 50
/** 계속 작업하는 동안 자동 버전을 남기는 간격. 함께 편집하면 서버가 같은 간격으로 남긴다. */
const VERSION_INTERVAL = 30 * 60 * 1000
/** 버전을 남기기 전에 보낸 편집이 서버에 저장되기를 기다리는 시간 */
const SENT_TIMEOUT = 5000

/**
 * 열려 있는 워크스페이스의 편집 상태. 패널이나 2D·3D를 바꿔도 유지된다.
 * 지난 버전을 보는 동안(preview)에는 그 버전의 페이지가 보이고 아무것도 바뀌지 않는다.
 * AI 배치 추천을 보는 동안(suggestion)에는 추천대로 옮긴 페이지가 보이고, 적용하기 전에는 아무것도 바뀌지 않는다.
 * 함께 편집하는 워크스페이스(shared)는 이 브라우저 대신 서버에 저장하고 다른 사람의 변경을 받는다.
 */
export const useLayoutEditorStore = defineStore('layout-editor', () => {
  const library = useWorkspaceStore()
  const versions = useVersionStore()

  const workspace = shallowRef<Workspace>()
  const pageId = ref('')
  const preview = shallowRef<LoadedVersion>()
  const suggestion = shallowRef<PlacementSuggestion>()
  /** 페이지를 받아 오는 중인 서버 버전 */
  const opening = ref<string>()
  const selectedId = ref<string>()
  /** 끄는 가구를 벽·다른 가구에 맞춘 기준선. 화면 안내용이라 저장하지 않는다. */
  const snapGuides = shallowRef<SnapGuide[]>([])
  const focusedRoomId = ref('')
  const mode = ref<ViewMode>('3d')
  /** 도면에 문과 문 사이 길을 그린다. 길은 2D 도면에만 그리므로 켜면 2D로 바꾼다. */
  const showLiving = ref(false)
  watch(showLiving, (shown) => {
    if (shown) mode.value = '2d'
  })
  /**
   * 채광 보기. 날짜(YYYY-MM-DD)·시각(0시부터 분, 한국 표준시)·지역은 보는 사람마다 다르다.
   * 북쪽 방향은 집 구조라 페이지에 저장한다(page.north).
   */
  const sunlight = ref<{ day: string; minutes: number; regionId: string }>()
  const saveState = ref<SaveState>('empty')
  /** 로그인 없이 체험하는 예시 공간. 편집은 되지만 이 브라우저에도 저장하지 않는다. */
  const demo = ref(false)
  const past = shallowRef<Step[]>([])
  const future = shallowRef<Step[]>([])
  const shared = shallowRef<SharedWorkspace>()
  const connection = ref<ConnectionState>('connecting')
  /** 나를 뺀 접속자 */
  const others = shallowRef<Participant[]>([])
  /** 서버가 받지 않은 편집을 되돌렸음을 알린다. */
  const rejected = ref(false)
  /** 서버로 옮기거나 서버의 배치를 받는 동안에는 편집이 사라지지 않도록 막는다. */
  const locked = ref(false)
  /** 서버에 이미 배치가 있어 이 브라우저의 페이지를 올리지 않은 워크스페이스 */
  const uploadSkipped = ref<number>()
  /** 내가 편집할 때마다 늘어난다. 기다리는 동안 새로 편집했는지 확인한다. */
  let edits = 0
  /** 서버가 내 편집을 버릴 때마다 늘어난다. 기다리던 편집이 모두 저장됐는지 확인한다. */
  let rejections = 0
  let session: SyncSession | undefined
  let timer: ReturnType<typeof setTimeout> | undefined
  /** 이번에 처음 고치기 전의 상태. 지난 작업을 버전으로 남기는 데 쓴다. */
  let opened: Workspace | undefined
  let versionedAt = 0
  /** 버전을 여는 동안 다른 버전을 고르거나 작업을 바꾸면 늦게 온 응답을 버린다. */
  let showing = 0

  /** 지금 배치에 추천을 얹은 결과. 보는 동안 다른 사람이 바꾼 가구도 반영된다. */
  const suggested = computed(() => {
    const target = suggestion.value
    const current = workspace.value?.pages.find(({ id }) => id === target?.pageId)
    return target && current ? { before: current, ...placeSuggestion(current, target) } : undefined
  })
  const pages = computed(() => {
    if (preview.value) return preview.value.pages
    const current = workspace.value?.pages ?? []
    const shown = suggested.value
    return shown ? current.map((item) => (item.id === shown.page.id ? shown.page : item)) : current
  })
  const page = computed(() => pages.value.find(({ id }) => id === pageId.value) ?? pages.value[0])
  const rooms = computed(() => page.value?.rooms ?? [])
  /** 내가 보는 페이지를 다른 사람에게 알린다. 지난 버전을 보는 동안에는 바꾸지 않는다. */
  watch(
    () => (preview.value ? undefined : page.value?.id),
    (id) => id && session?.look(id),
  )
  const furniture = computed(() => page.value?.furniture ?? [])
  const selected = computed(() => furniture.value.find(({ id }) => id === selectedId.value))
  const issues = computed(() =>
    rooms.value.length
      ? findPlacementIssues({ rooms: rooms.value, furniture: furniture.value })
      : new Map<string, never>(),
  )
  /** 지나갈 길·가구 앞 공간·콘센트 거리. 쓰는 화면이 있을 때만 계산된다. */
  const living = computed(() => findLivingIssues({ rooms: rooms.value, furniture: furniture.value }))

  /** 채광 보기의 해 위치. region·times는 패널에, plan은 3D 장면에 쓴다. */
  const sun = computed(() => {
    const state = sunlight.value
    if (!state) return undefined
    const region = REGIONS.find(({ id }) => id === state.regionId) ?? REGIONS[0]!
    const position = sunPosition(koreaTime(state.day, state.minutes), region.latitude, region.longitude)
    return {
      ...position,
      region,
      times: sunTimes(state.day, region.latitude, region.longitude),
      plan: { azimuth: planAzimuth(position.azimuth, page.value?.north ?? 0), altitude: position.altitude },
    }
  })
  const isViewer = computed(() => shared.value?.role === 'VIEWER')
  const readOnly = computed(
    () => !!preview.value || !!suggestion.value || isViewer.value || locked.value,
  )
  /** 추천을 보기 전과 후에 간섭이 있는 가구 수. 방이 없으면 편집 화면처럼 따지지 않는다. */
  const suggestionReport = computed(() => {
    const shown = suggested.value
    if (!shown || !suggestion.value) return undefined
    const count = (target: Page) => (target.rooms.length ? findPlacementIssues(target).size : 0)
    return {
      summary: suggestion.value.summary,
      mibt: suggestion.value.mibt,
      moved: shown.moved.length,
      added: shown.added.length,
      missing: shown.missing.length,
      issuesBefore: count(shown.before),
      issuesAfter: count(shown.page),
    }
  })
  // 보던 추천의 페이지를 다른 사람이 지우면 추천을 닫는다.
  watch(
    () => !!suggestion.value && !suggested.value,
    (gone) => {
      if (gone) suggestion.value = undefined
    },
  )
  const canUndo = computed(() => !readOnly.value && past.value.some(({ undo }) => undo.length))
  const canRedo = computed(() => !readOnly.value && future.value.some(({ redo }) => redo.length))

  function reset(next: Workspace, state: SaveState) {
    clearTimeout(timer)
    timer = undefined
    leave()
    demo.value = false
    locked.value = false
    workspace.value = next
    preview.value = undefined
    suggestion.value = undefined
    opening.value = undefined
    showing++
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

  /** 체험용 예시 공간을 연다. 저장·버전 기록을 하지 않아 창을 닫으면 사라진다. */
  function openDemo(target: Workspace) {
    reset(target, 'saved')
    demo.value = true
    opened = undefined
  }

  /** 공동 편집 연결을 끝낸다. */
  function leave() {
    session?.close()
    session = undefined
    shared.value = undefined
    others.value = []
    rejected.value = false
    uploadSkipped.value = undefined
  }

  /**
   * 함께 편집하는 워크스페이스를 연다. 서버의 배치를 받거나 열 수 없다고 확인되면 끝난다.
   * @param upload 서버로 옮길 이 브라우저의 페이지. 서버에 아직 배치가 없을 때만 올린다.
   * @param uploaded 올린 페이지를 서버가 저장했다고 답하면 부른다. 화면을 떠나 연결을 닫으면 부르지 않는다.
   */
  function openShared(
    target: SharedWorkspace,
    upload?: Page[],
    onUploaded?: () => void,
  ): Promise<boolean> {
    const { id, name, createdAt, updatedAt } = target
    reset({ id: String(id), name, createdAt, updatedAt, pages: [] }, 'saved')
    shared.value = target
    locked.value = true
    connection.value = 'connecting'
    return new Promise((resolve) => {
      let received = false
      let uploaded = false
      const current = createSyncSession(String(id), {
        pages(next) {
          if (!workspace.value) return
          workspace.value = { ...workspace.value, pages: next }
          if (!received) {
            received = true
            if (!upload) opened = workspace.value
          }
          if (preview.value) return
          if (!next.some((item) => item.id === pageId.value)) pageId.value = next[0]?.id ?? ''
          dropMissing()
        },
        remote: keepRemote,
        state(next) {
          connection.value = next
          if (next === 'online') {
            locked.value = false
            if (upload && workspace.value?.pages.every(isBlank)) {
              uploaded = update({ pages: upload }).length > 0
              if (!uploaded) onUploaded?.()
            } else if (upload) uploadSkipped.value = id
            upload = undefined
            resolve(true)
          } else if (next === 'login' || next === 'denied') resolve(false)
          // 처음 연결이 안 되면 화면을 열어 두고 다시 연결한다. 받기 전에는 편집을 막는다.
          else if (next === 'offline' && !upload) resolve(true)
        },
        role(role) {
          if (shared.value) shared.value = { ...shared.value, role }
        },
        name(name) {
          if (shared.value && shared.value.name !== name) shared.value = { ...shared.value, name }
          if (workspace.value && workspace.value.name !== name)
            workspace.value = { ...workspace.value, name }
        },
        participants(everyone, connectionId) {
          others.value = everyone.filter((item) => item.connectionId !== connectionId)
        },
        pending(pending) {
          saveState.value = pending ? 'saving' : 'saved'
          if (pending) return
          recordRegularly()
          if (uploaded) {
            uploaded = false
            onUploaded?.()
          }
        },
        rejected() {
          rejections++
          rejected.value = true
          // 올린 페이지가 거절됐을 수 있다. 경고를 닫은 뒤 다른 편집이 저장돼도 옮기기를 마치지 않는다.
          uploaded = false
        },
      })
      session = current
    })
  }

  const isBlank = (item: Page) => !item.rooms.length && !item.furniture.length && !item.floorPlan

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
  const recordQuietly = (target: Workspace) => {
    if (!demo.value) void versions.record(target).catch(() => undefined)
  }

  /** 함께 편집하면 서버가 편집 전 상태를 자동 버전으로 남긴다. */
  function recordRegularly() {
    if (shared.value) return
    if (!workspace.value || Date.now() - versionedAt < VERSION_INTERVAL) return
    versionedAt = Date.now()
    recordQuietly(workspace.value)
  }

  async function save() {
    clearTimeout(timer)
    timer = undefined
    const target = workspace.value
    if (!target || saveState.value === 'empty') return
    if (demo.value) {
      saveState.value = 'saved'
      return
    }
    try {
      await library.save(target)
      if (workspace.value === target) saveState.value = 'saved'
      recordRegularly()
    } catch {
      saveState.value = 'failed'
    }
  }

  function update(change: Partial<Workspace>): EditOperation[] {
    if (!workspace.value || readOnly.value) return []
    if (opened) {
      if (!shared.value) recordQuietly(opened)
      opened = undefined
    }
    edits++
    const operations = change.pages ? diffPages(workspace.value.pages, change.pages) : []
    // 함께 편집할 때는 서버가 적용할 결과를 그대로 보여 준다. 순서만 바뀐 것은 편집으로 전달되지 않는다.
    const pages =
      session && change.pages ? applyOperations(workspace.value.pages, operations) : change.pages
    workspace.value = {
      ...workspace.value,
      ...change,
      ...(pages && { pages }),
      updatedAt: new Date().toISOString(),
    }
    if (session) session.push(operations)
    else saveLater()
    return operations
  }

  function saveLater() {
    if (!workspace.value) return
    const isEmpty = workspace.value.pages.every((item) => !item.rooms.length)
    if (isEmpty && saveState.value === 'empty') return
    saveState.value = 'saving'
    clearTimeout(timer)
    timer = setTimeout(() => void save(), SAVE_DELAY)
  }

  /** 페이지를 바꾸고, 바뀐 부분을 마지막 실행 취소 지점에 더한다. */
  function change(next: Page[]) {
    const before = pages.value
    const operations = update({ pages: next })
    const step = past.value.at(-1)
    if (!operations.length || !step) return
    const recorded: Step = {
      ...step,
      undo: appendOperations(diffPages(next, before), step.undo),
      redo: appendOperations(step.redo, operations),
    }
    past.value = [...past.value.slice(0, -1), recorded]
  }

  /**
   * 다른 사람이 바꾼 속성은 실행 취소와 다시 실행에서 빼서 오래된 값으로 덮지 않는다.
   * 아직 저장되지 않은 내 편집이 그 위에 남아 있으면, 되돌렸을 때 다른 사람의 값이 나오게 한다.
   */
  function keepRemote(operations: readonly EditOperation[]) {
    for (const operation of operations) {
      if (operation.type !== 'set') continue
      const isSame = (other: EditOperation) =>
        other.target === operation.target &&
        other.pageId === operation.pageId &&
        other.id === operation.id
      const shown = workspace.value?.pages.find(({ id }) => id === operation.pageId)
      const item =
        operation.target === 'page'
          ? shown
          : shown?.[operation.target === 'room' ? 'rooms' : 'furniture'].find(
              ({ id }) => id === operation.id,
            )
      for (const [key, value] of Object.entries(operation.value)) {
        const current = (item as Record<string, unknown> | undefined)?.[key] ?? null
        const covered = JSON.stringify(current) !== JSON.stringify(value)
        const rewrite = (list: EditOperation[], replace: boolean) =>
          list.flatMap((own): EditOperation[] => {
            if (own.type !== 'set' || !isSame(own) || !(key in own.value)) return [own]
            const { [key]: _, ...rest } = own.value
            const next = replace ? { ...rest, [key]: value } : rest
            return Object.keys(next).length ? [{ ...own, value: next }] : []
          })
        if (covered) {
          past.value = past.value.map((step) => ({ ...step, undo: rewrite(step.undo, true) }))
          continue
        }
        for (const steps of [past, future])
          steps.value = steps.value.map((step) => ({
            ...step,
            undo: rewrite(step.undo, false),
            redo: rewrite(step.redo, false),
          }))
      }
    }
  }

  const replacePage = (id: string | undefined, values: Partial<Page>) =>
    change(pages.value.map((item) => (item.id === id ? { ...item, ...values } : item)))
  const apply = (values: Partial<Page>) => replacePage(page.value?.id, values)

  /** 실행 취소 지점을 만든다. 드래그는 시작할 때 한 번만 부른다. */
  function checkpoint() {
    if (readOnly.value) return
    const done = past.value.filter(({ undo }) => undo.length)
    past.value = [...done, { undo: [], redo: [], pageId: page.value?.id ?? '' }].slice(
      -HISTORY_LIMIT,
    )
    future.value = []
  }

  function commit(values: Partial<Page>) {
    checkpoint()
    apply(values)
  }

  /** 지금 페이지에 없는 가구·방은 선택을 푼다. */
  function dropMissing() {
    if (!selected.value) selectedId.value = undefined
    if (!rooms.value.some(({ id }) => id === focusedRoomId.value)) focusedRoomId.value = ''
  }

  function travel(from: typeof past, to: typeof past, direction: 'undo' | 'redo') {
    const steps = from.value.filter((step) => step[direction].length)
    const target = steps.at(-1)
    if (!target || readOnly.value) return
    from.value = steps.slice(0, -1)
    to.value = [...to.value, { ...target, pageId: page.value?.id ?? '' }]
    update({ pages: applyOperations(pages.value, target[direction]) })
    if (pages.value.some(({ id }) => id === target.pageId)) pageId.value = target.pageId
    dropMissing()
  }
  const undo = () => travel(past, future, 'undo')
  const redo = () => travel(future, past, 'redo')

  async function rename(input: string) {
    const name = input.trim()
    if (!name || name === workspace.value?.name) return
    if (!shared.value) return void update({ name })
    const { id, role } = shared.value
    if (role !== 'OWNER') return
    const renamed = await renameSharedWorkspace(shared.value, name)
    if (shared.value?.id !== id || !workspace.value) return
    shared.value = { ...shared.value, name: renamed.name }
    workspace.value = { ...workspace.value, name: renamed.name }
    session?.renamed(renamed.name)
  }
  const select = (id?: string) => (selectedId.value = id)

  /** 추천을 보다가 다른 페이지로 가면 추천을 닫는다. 보이지 않는 페이지에 적용하지 않기 위해서다. */
  function openPage(id: string) {
    if (suggestion.value && suggestion.value.pageId !== id) suggestion.value = undefined
    pageId.value = id
    dropMissing()
  }

  /** 지금 페이지 바로 뒤에 넣고 연다. */
  function insertPage(next: Page) {
    if (readOnly.value) return
    checkpoint()
    const index = pages.value.findIndex(({ id }) => id === page.value?.id) + 1
    change([...pages.value.slice(0, index), next, ...pages.value.slice(index)])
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
    if (readOnly.value || pages.value.length < 2) return
    const index = pages.value.findIndex((item) => item.id === id)
    checkpoint()
    change(pages.value.filter((item) => item.id !== id))
    if (pageId.value === id) openPage(pages.value[Math.max(0, index - 1)]!.id)
  }

  const setWallpaper = (wallpaper: Wallpaper) => {
    if (wallpaper !== page.value?.wallpaper) commit({ wallpaper })
  }

  /** 채광 보기를 켜고 끈다. 처음 켜면 오늘 오후 2시, 프로젝트 주소의 지역으로 연다. */
  function toggleSunlight() {
    if (sunlight.value) {
      sunlight.value = undefined
      return
    }
    // 한국 표준시 기준 오늘
    const today = new Date(Date.now() + 9 * 3_600_000).toISOString().slice(0, 10)
    sunlight.value = { day: today, minutes: 14 * 60, regionId: regionOf(shared.value?.address).id }
    mode.value = '3d'
  }

  function setSunlight(change: Partial<{ day: string; minutes: number; regionId: string }>) {
    if (sunlight.value) sunlight.value = { ...sunlight.value, ...change }
  }

  /** 실제 북쪽 방향(도면 위쪽에서 시계 방향 각도)을 정한다. 0~359로 맞춘다. */
  function setNorth(north: number) {
    const next = ((Math.round(north) % 360) + 360) % 360
    if (next !== (page.value?.north ?? 0)) commit({ north: next })
  }

  /**
   * 지난 버전을 읽기 전용으로 연다. 비우면 지금 작업으로 돌아온다.
   * 서버 버전은 페이지를 받아 온 뒤에 열고, 받지 못하면 지금 화면을 그대로 둔다.
   */
  async function showVersion(version?: WorkspaceVersion) {
    const current = ++showing
    opening.value = undefined
    if (version && !version.pages) {
      opening.value = version.id
      try {
        const loaded = await versions.open(version)
        if (current !== showing) return
        preview.value = loaded
      } finally {
        if (current === showing) opening.value = undefined
      }
    } else preview.value = version as LoadedVersion | undefined
    // 버전을 받은 뒤에 닫아야 받지 못했을 때 보던 추천이 남는다. 버전을 닫는 것(undefined)은 추천과 상관없다.
    if (version) suggestion.value = undefined
    dropMissing()
  }

  /**
   * 서버는 자기가 가진 배치를 버전으로 남기므로, 보낸 편집이 저장될 때까지 기다린다.
   * 저장되지 않거나 거절되면 버전이 빠진 편집을 담지 않도록 실패로 끝낸다.
   */
  function whenSent(): Promise<void> {
    if (!hasUnsent.value) return Promise.resolve()
    const before = rejections
    session?.flush()
    return new Promise((resolve, reject) => {
      const timeout = setTimeout(() => {
        stop()
        reject(new Error('편집이 아직 서버에 저장되지 않았습니다.'))
      }, SENT_TIMEOUT)
      const stop = watch(hasUnsent, (unsent) => {
        if (unsent) return
        stop()
        clearTimeout(timeout)
        if (rejections !== before) reject(new Error('서버가 편집을 저장하지 않았습니다.'))
        else resolve()
      })
    })
  }

  /**
   * 기다린 뒤 지금 작업에 버전을 남긴다. 기다리는 동안 다른 작업을 열었으면 그 작업에 남기지 않는다.
   * 대기가 끝난 뒤 이어서 실행되기 전에도 작업이 바뀔 수 있어, 남기기 바로 앞에서 확인한다.
   */
  async function recordAfterSent(name?: string) {
    const target = workspace.value?.id
    const current = session
    await whenSent()
    if (!workspace.value || workspace.value.id !== target || session !== current) {
      throw new Error('기다리는 동안 다른 작업을 열었습니다.')
    }
    await versions.record(workspace.value, name)
  }

  async function saveVersion(name: string) {
    if (!workspace.value) return
    await recordAfterSent(name)
    versionedAt = Date.now()
  }
  /** 지금 작업을 먼저 버전으로 남겨서, 복원한 뒤에도 돌아올 수 있다. */
  async function restoreVersion(version: LoadedVersion) {
    if (!workspace.value || isViewer.value || locked.value) return
    const { id } = workspace.value
    const before = edits
    // 버전의 평면도는 서버에서 정리됐을 수 있다(이 브라우저에만 남은 버전, 서버 기록에서 밀려난 자동 버전).
    // 다른 참여자도 보도록 이 브라우저의 사본을 먼저 다시 올린다. 서버에 이미 있으면 바뀌지 않는다.
    const imageIds = version.pages.flatMap(({ floorPlan }) =>
      floorPlan ? [floorPlan.imageId] : [],
    )
    const current = session
    await reuploadFloorPlanImages(id, imageIds)
    // 기다리는 동안 작업을 다시 열었거나 미리보기를 닫았으면 버전도 남기지 않는다.
    if (workspace.value?.id !== id || session !== current || preview.value !== version) return
    await recordAfterSent()
    // 기다리는 동안 다른 작업을 열었거나, 미리보기를 닫았거나, 새로 편집했으면 복원하지 않는다.
    const changed = workspace.value.id !== id || preview.value !== version || edits !== before
    if (changed || locked.value) return
    preview.value = undefined
    checkpoint()
    change(version.pages)
    dropMissing()
  }

  /**
   * AI가 돌려준 배치 추천을 미리본다. 지난 버전을 보던 중이면 지금 작업으로 돌아온다.
   * @returns 읽을 수 없으면 사용자에게 보여 줄 이유
   */
  function showSuggestion(value: unknown): string | undefined {
    if (!workspace.value) return '열려 있는 작업이 없어요.'
    const read = readSuggestion(value)
    if (read.error !== undefined) return read.error
    const target = read.suggestion.pageId
    if (!workspace.value.pages.some(({ id }) => id === target)) return '추천한 페이지가 없어요.'
    showing++
    opening.value = undefined
    preview.value = undefined
    suggestion.value = read.suggestion
    pageId.value = target
    selectedId.value = undefined
    dropMissing()
    return undefined
  }

  /** 보던 추천을 그대로 저장한다. 한 번의 실행 취소로 되돌린다. */
  function applySuggestion() {
    const shown = suggested.value
    if (!shown || isViewer.value || locked.value) return
    suggestion.value = undefined
    // 바뀌는 가구가 없으면 실행 취소 지점을 만들지 않는다. 만들면 다시 실행 기록이 지워진다.
    if (!shown.moved.length && !shown.added.length) return
    checkpoint()
    replacePage(shown.page.id, { furniture: shown.page.furniture })
  }

  /**
   * 보던 추천을 새 페이지(추천안)로 저장한다. 원래 페이지는 그대로 두고, 실행 취소 한 번으로 추천안이 사라진다.
   * 이름은 "AI 추천 · 주제"이고 겹치면 번호를 붙인다. 추천 요약과 가구별 이유는 페이지 메모로 남긴다.
   * @returns 저장하지 못했으면 사용자에게 보여 줄 이유
   */
  function saveSuggestionAsPage(): string | undefined {
    const shown = suggested.value
    const target = suggestion.value
    if (!shown || !target) return '저장할 추천이 없어요.'
    if (isViewer.value || locked.value) return '지금은 저장할 수 없어요.'
    const current = workspace.value?.pages ?? []
    if (current.length >= MAX_PAGES)
      return `페이지는 ${MAX_PAGES}개까지 만들 수 있어요. 쓰지 않는 페이지를 지운 뒤 다시 저장해 주세요.`
    const names = new Map(shown.page.furniture.map(({ id, name }) => [id, name]))
    const reasons = target.moves
      .filter(({ furnitureId, reason }) => reason && shown.moved.includes(furnitureId))
      .map(({ furnitureId, reason }) => `- ${names.get(furnitureId) ?? '가구'}: ${reason}`)
      .concat(target.adds.filter(({ reason }) => reason).map(({ name, reason }) => `- 새 ${name}: ${reason}`))
    const taste = target.mibt && `MIBT 취향 반영: ${target.mibt}`
    const note = [target.summary, taste, ...reasons].filter(Boolean).join('\n').slice(0, PAGE_NOTE_MAX)
    const next = createPage(suggestionPageName(current, target.topic), {
      ...shown.page,
      ...(note ? { note } : { note: undefined }),
    })
    // 미리보기 중에는 편집이 잠겨 있으므로 먼저 닫고 넣는다.
    suggestion.value = undefined
    pageId.value = shown.before.id
    insertPage(next)
    return undefined
  }

  const cancelSuggestion = () => (suggestion.value = undefined)

  function saveRoom(input: RoomInput, id?: string) {
    const previous = rooms.value.find((room) => room.id === id)
    const room = toRoom(input, previous)
    const next = previous
      ? rooms.value.map((item) => (item.id === id ? room : item))
      : [...rooms.value, room]
    commit(arrangeRooms(rooms.value, next, furniture.value))
  }

  /** 방 이름만 바꾼다. 평면도로 만든 방도 자리를 그대로 두고 이름만 고칠 수 있다. */
  function renameRoom(roomId: string, name: string) {
    const next = name.trim().slice(0, 20)
    const room = rooms.value.find(({ id }) => id === roomId)
    if (!room || !next || next === room.name) return
    // 처음 바꿀 때 원래 종류를 남겨, 새 이름 옆에 흐리게 보여 준다.
    const type = room.type ?? roomTypeOf(room.name)
    commit({
      rooms: rooms.value.map((item) => (item.id === roomId ? { ...item, name: next, type } : item)),
    })
  }

  /** 방의 콘센트 목록을 바꾼다. 벽 길이를 넘는 위치는 벽 끝에 맞춘다. */
  function setOutlets(roomId: string, outlets: readonly Outlet[]) {
    const room = rooms.value.find(({ id }) => id === roomId)
    if (!room) return
    const length = (wall: Outlet['wall']) =>
      wall === 'north' || wall === 'south' ? room.width : room.depth
    const next = outlets.map(({ wall, offset }) => ({
      wall,
      offset: Math.min(Math.max(0, Math.round(offset)), length(wall)),
    }))
    commit({ rooms: rooms.value.map((item) => (item.id === roomId ? { ...item, outlets: next } : item)) })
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

  /** 카탈로그나 사진에서 고른 가구를 지금 방 가운데에 놓는다. 사진으로 넣으면 실물 색(tone)도 있다. */
  function addFurniture({ kind, name, width, depth, height, tone }: CatalogItem & { tone?: FurnitureTone }) {
    const room =
      rooms.value.find(({ id }) => id === focusedRoomId.value) ??
      (selected.value && findRoomAt(selected.value, rooms.value)) ??
      rooms.value[0]
    if (!room || readOnly.value) return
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
      ...(tone && { tone }),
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
    const { guides, ...position } = snapFurniture({ ...item, x, z }, rooms.value, furniture.value)
    snapGuides.value = guides
    if (position.x === item.x && position.z === item.z) return
    apply({ furniture: replaceFurniture(id, position) })
  }
  /** 끌기를 마치면 기준선을 지운다. */
  function endDrag() {
    snapGuides.value = []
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
  async function flush() {
    session?.flush()
    if (timer !== undefined) await save()
  }
  const reconnect = () => session?.reconnect()
  /** 서버가 저장했다고 아직 답하지 않은 편집이 있는지. 연결이 끊긴 것은 늦게 알 수 있어 답만 믿는다. */
  const hasUnsent = computed(() => !!shared.value && saveState.value === 'saving')

  return {
    workspace,
    pages,
    page,
    preview,
    suggestion,
    suggestionReport,
    opening,
    rooms,
    furniture,
    selectedId,
    selected,
    issues,
    living,
    showLiving,
    sunlight,
    sun,
    focusedRoomId,
    mode,
    saveState,
    canUndo,
    canRedo,
    readOnly,
    isViewer,
    shared,
    connection,
    others,
    rejected,
    locked,
    uploadSkipped,
    hasUnsent,
    open,
    openDemo,
    demo,
    openShared,
    leave,
    reconnect,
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
    toggleSunlight,
    setSunlight,
    setNorth,
    showVersion,
    saveVersion,
    restoreVersion,
    showSuggestion,
    applySuggestion,
    saveSuggestionAsPage,
    cancelSuggestion,
    saveRoom,
    renameRoom,
    setOutlets,
    removeRoom,
    startWithSample,
    applyFloorPlan,
    addFurniture,
    updateFurniture,
    dragFurniture,
    endDrag,
    snapGuides,
    nudgeSelected,
    rotateSelected,
    removeSelected,
  }
})
