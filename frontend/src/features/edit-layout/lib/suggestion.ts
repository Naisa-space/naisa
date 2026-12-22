import { FURNITURE_CATALOG, type Furniture, type FurnitureKind, type Page, type Rotation } from '@/entities/workspace'

/**
 * AI가 추천한 가구 위치 하나. 좌표와 회전은 편집 화면·챗봇 조회(findLayout)와 같다.
 * x·z는 가구 중심(mm), rotation은 위에서 본 시계 방향 각도다.
 */
export interface FurnitureMove {
  furnitureId: string
  x: number
  z: number
  rotation: Rotation
  /** 왜 옮기는지 한 문장 */
  reason?: string
}

/**
 * "남이사 대신 도와주기"로 AI가 새로 놓는 가구. 크기는 회전 0 기준 mm다.
 * id는 읽을 때 한 번 만들어, 미리보기를 다시 계산해도 같은 가구로 남는다.
 */
export interface FurnitureAdd {
  id: string
  kind: FurnitureKind
  name: string
  width: number
  depth: number
  height: number
  x: number
  z: number
  rotation: Rotation
  reason?: string
}

/** AI 배치 추천. 페이지 하나의 기존 가구를 옮기고, 맡긴 경우 새 가구를 놓는다. 형식은 docs/07_API_SPEC.md의 제안을 따른다. */
export interface PlacementSuggestion {
  pageId: string
  summary: string
  /** 추천의 주된 근거(배치·풍수·동선·채광·수납). 추천안 이름에 쓴다. */
  topic?: string
  /** 추천에 반영한 MIBT 취향 이름. 서버가 사용자의 MIBT 결과에서 찾아 붙인다. */
  mibt?: string
  moves: FurnitureMove[]
  /** 새로 놓는 가구. 없으면 빈 배열 */
  adds: FurnitureAdd[]
}

export const MAX_MOVES = 200
export const SUMMARY_MAX = 200
export const TOPIC_MAX = 10
export const MIBT_NAME_MAX = 60
export const MAX_ADDS = 20
export const ADD_NAME_MAX = 30
/** 가구 한 변의 상한(mm). 서버 ProposeLayoutTool.SIZE_MAX와 같다. */
export const ADD_SIZE_MAX = 10_000
const KINDS: ReadonlySet<string> = new Set(FURNITURE_CATALOG.map(({ kind }) => kind))
/** 집 한 채보다 넉넉히 크다. 이보다 먼 좌표는 잘못 만든 값으로 본다. */
const COORDINATE_LIMIT = 100_000
const ROTATIONS: readonly number[] = [0, 90, 180, 270]

export type ReadResult =
  { suggestion: PlacementSuggestion; error?: undefined } | { suggestion?: undefined; error: string }

const isObject = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value)
const isCoordinate = (value: unknown): value is number =>
  typeof value === 'number' && Number.isFinite(value) && Math.abs(value) <= COORDINATE_LIMIT
const fail = (error: string): ReadResult => ({ error })

/**
 * AI가 돌려준 값을 추천으로 읽는다. 하나라도 틀리면 일부만 보여 주지 않고 읽지 않는다.
 * 없는 가구는 여기서 따지지 않는다. 추천을 만든 뒤 누군가 지웠을 수 있어 미리볼 때 빼고 알린다.
 */
export function readSuggestion(value: unknown): ReadResult {
  if (!isObject(value)) return fail('추천 형식이 아니에요.')
  const { pageId, summary = '', topic, mibt, moves, adds = [] } = value
  if (typeof pageId !== 'string' || !pageId) return fail('어느 페이지의 추천인지 알 수 없어요.')
  if (typeof summary !== 'string' || summary.length > SUMMARY_MAX)
    return fail(`요약은 ${SUMMARY_MAX}자 이하 글이어야 해요.`)
  if (topic !== undefined && (typeof topic !== 'string' || !topic.trim() || topic.length > TOPIC_MAX))
    return fail(`주제는 ${TOPIC_MAX}자 이하 글이어야 해요.`)
  // 취향 표시는 덤이다. 형식이 틀리면 추천은 그대로 보여 주고 취향만 뺀다.
  const mibtName =
    isObject(mibt) && typeof mibt.name === 'string' && mibt.name.trim() && mibt.name.length <= MIBT_NAME_MAX
      ? mibt.name.trim()
      : undefined
  if (!Array.isArray(moves)) return fail('옮길 가구 목록이 아니에요.')
  if (!Array.isArray(adds)) return fail('새 가구 목록이 아니에요.')
  if (!moves.length && !adds.length) return fail('옮기거나 놓을 가구가 없어요.')
  if (adds.length > MAX_ADDS) return fail(`새 가구는 한 번에 ${MAX_ADDS}개까지 놓을 수 있어요.`)
  if (moves.length > MAX_MOVES) return fail(`한 번에 가구 ${MAX_MOVES}개까지 옮길 수 있어요.`)

  const seen = new Set<string>()
  const read: FurnitureMove[] = []
  for (const [index, move] of moves.entries()) {
    const at = `${index + 1}번째 가구`
    if (!isObject(move) || typeof move.furnitureId !== 'string' || !move.furnitureId)
      return fail(`${at}를 알 수 없어요.`)
    if (seen.has(move.furnitureId)) return fail(`${at}는 앞에서 이미 옮겼어요.`)
    seen.add(move.furnitureId)
    if (!isCoordinate(move.x) || !isCoordinate(move.z))
      return fail(`${at}의 위치가 숫자가 아니에요.`)
    if (typeof move.rotation !== 'number' || !ROTATIONS.includes(move.rotation))
      return fail(`${at}의 회전은 0·90·180·270 중 하나여야 해요.`)
    if (move.reason !== undefined && typeof move.reason !== 'string')
      return fail(`${at}의 이유는 글이어야 해요.`)
    read.push({
      furnitureId: move.furnitureId,
      // 편집 화면은 mm 정수로 다룬다.
      x: Math.round(move.x),
      z: Math.round(move.z),
      rotation: move.rotation as Rotation,
      ...(move.reason && { reason: move.reason }),
    })
  }
  const placed: FurnitureAdd[] = []
  for (const [index, add] of adds.entries()) {
    const at = `새 가구 ${index + 1}번`
    if (!isObject(add) || typeof add.kind !== 'string' || !KINDS.has(add.kind))
      return fail(`${at}의 종류를 알 수 없어요.`)
    if (typeof add.name !== 'string' || !add.name.trim() || add.name.trim().length > ADD_NAME_MAX)
      return fail(`${at}의 이름은 ${ADD_NAME_MAX}자 이하 글이어야 해요.`)
    const sizes = [add.width, add.depth, add.height]
    if (!sizes.every((size) => typeof size === 'number' && size >= 1 && size <= ADD_SIZE_MAX))
      return fail(`${at}의 크기가 올바르지 않아요.`)
    if (!isCoordinate(add.x) || !isCoordinate(add.z)) return fail(`${at}의 위치가 숫자가 아니에요.`)
    if (typeof add.rotation !== 'number' || !ROTATIONS.includes(add.rotation))
      return fail(`${at}의 회전은 0·90·180·270 중 하나여야 해요.`)
    if (add.reason !== undefined && typeof add.reason !== 'string') return fail(`${at}의 이유는 글이어야 해요.`)
    placed.push({
      id: crypto.randomUUID(),
      kind: add.kind as FurnitureKind,
      name: add.name.trim(),
      width: Math.round(add.width as number),
      depth: Math.round(add.depth as number),
      height: Math.round(add.height as number),
      x: Math.round(add.x),
      z: Math.round(add.z),
      rotation: add.rotation as Rotation,
      ...(add.reason && { reason: add.reason }),
    })
  }
  return {
    suggestion: {
      pageId,
      summary,
      ...(topic && { topic: topic.trim() }),
      ...(mibtName && { mibt: mibtName }),
      moves: read,
      adds: placed,
    },
  }
}

/** 추천대로 옮긴 페이지. moved는 실제로 위치나 회전이 바뀐 가구, missing은 페이지에 없는 가구다. */
export function placeSuggestion(page: Page, suggestion: PlacementSuggestion) {
  const moves = new Map(suggestion.moves.map((move) => [move.furnitureId, move]))
  const moved: string[] = []
  const furniture = page.furniture.map((item) => {
    const move = moves.get(item.id)
    if (!move) return item
    const { x, z, rotation } = move
    if (item.x === x && item.z === z && item.rotation === rotation) return item
    moved.push(item.id)
    return { ...item, x, z, rotation }
  })
  const present = new Set(page.furniture.map(({ id }) => id))
  const missing = suggestion.moves
    .map(({ furnitureId }) => furnitureId)
    .filter((id) => !present.has(id))
  // 새 가구는 사야 할 것이므로 구매 예정(PLANNED)으로 놓고, 번호는 기존 가구 뒤에 잇는다.
  let number = Math.max(0, ...page.furniture.map((item) => item.number))
  const added: Furniture[] = suggestion.adds.map(({ reason: _reason, ...add }) => ({
    ...add,
    number: ++number,
    status: 'PLANNED',
  }))
  return {
    page: { ...page, furniture: [...furniture, ...added] },
    moved,
    added: added.map(({ id }) => id),
    missing,
  }
}
