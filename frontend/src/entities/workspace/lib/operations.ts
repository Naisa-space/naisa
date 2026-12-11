import type { Furniture, Page, Room } from '../model/types'

/**
 * 공동 편집에서 주고받는 편집 하나. 서버의 WorkspaceDocument와 같은 규칙으로 적용해야 한다.
 * 두 구현은 backend/src/test/resources/workspace-operations.json으로 같이 검사한다.
 */
interface Target {
  target: 'page' | 'room' | 'furniture'
  pageId: string
  /** 방이나 가구의 ID. 페이지가 대상이면 없다. */
  id?: string
}
export type EditOperation = Target &
  (
    | { type: 'insert'; after?: string; value: Page | Room | Furniture }
    | { type: 'set'; value: Record<string, unknown> }
    | { type: 'remove' }
  )

interface Item {
  id: string
}
const LISTS = { room: 'rooms', furniture: 'furniture' } as const

function applyToList<T extends Item>(
  items: T[],
  operation: EditOperation,
  id: string | undefined,
): T[] {
  if (operation.type === 'insert') {
    const value = operation.value as unknown as T
    if (items.some((item) => item.id === value.id)) return items
    // 앵커가 없으면 맨 앞, 찾을 수 없으면(빈 문자열 포함) 맨 뒤에 넣는다. 서버와 같은 규칙이다.
    const after =
      operation.after == null ? -1 : items.findIndex((item) => item.id === operation.after)
    const index = operation.after != null && after < 0 ? items.length : after + 1
    return [...items.slice(0, index), value, ...items.slice(index)]
  }
  if (!items.some((item) => item.id === id)) return items
  if (operation.type === 'remove') return items.filter((item) => item.id !== id)
  return items.map((item) => {
    if (item.id !== id) return item
    const next: Record<string, unknown> = { ...item, ...operation.value }
    for (const key of Object.keys(operation.value)) if (next[key] === null) delete next[key]
    return next as unknown as T
  })
}

/** 편집을 차례로 적용한다. 그사이 지워진 항목의 편집은 버리고, 바뀌지 않은 항목은 같은 객체로 둔다. */
export function applyOperations(pages: Page[], operations: readonly EditOperation[]): Page[] {
  return operations.reduce((current, operation) => {
    if (operation.target === 'page') {
      // 두 사람이 남은 페이지를 동시에 지워도 하나는 남긴다.
      if (operation.type === 'remove' && current.length < 2) return current
      return applyToList(current, operation, operation.pageId)
    }
    const list = LISTS[operation.target]
    return current.map((page) => {
      if (page.id !== operation.pageId) return page
      const items = applyToList<Item>(page[list], operation, operation.id)
      return items === page[list] ? page : { ...page, [list]: items }
    })
  }, pages)
}

const same = (a: unknown, b: unknown) => a === b || JSON.stringify(a) === JSON.stringify(b)

function changedValues(before: object, after: object, skip: readonly string[]) {
  const from = before as Record<string, unknown>
  const to = after as Record<string, unknown>
  const keys = new Set([...Object.keys(from), ...Object.keys(to)])
  return Object.fromEntries(
    [...keys]
      .filter((key) => !skip.includes(key) && !same(from[key], to[key]))
      .map((key) => [key, to[key] ?? null]),
  )
}

/**
 * 편집이 길어 여러 번에 나눠 보내도 중간 상태가 서버 제한(페이지 수·크기)을 넘지 않게 지우기를 먼저 한다.
 * @param keepOne 페이지처럼 0개가 될 수 없는 목록. 모두 바꿀 때는 하나를 넣은 뒤에 마지막을 지운다.
 */
function diffList<T extends Item>(
  before: readonly T[],
  after: readonly T[],
  target: (item: T) => Target,
  skip: readonly string[],
  keepOne = false,
): EditOperation[] {
  if (before === after) return []
  const previous = new Map(before.map((item) => [item.id, item]))
  const kept = new Set(after.map(({ id }) => id))
  const changes = after.flatMap((item, index): EditOperation[] => {
    const from = previous.get(item.id)
    if (!from) {
      const value = item as unknown as Page | Room | Furniture
      return [{ type: 'insert', ...target(item), after: after[index - 1]?.id, value }]
    }
    if (from === item) return []
    const value = changedValues(from, item, skip)
    return Object.keys(value).length ? [{ type: 'set', ...target(item), value }] : []
  })
  const removes = before
    .filter(({ id }) => !kept.has(id))
    .map((item): EditOperation => ({ type: 'remove', ...target(item) }))
  const replacesAll = before.length > 0 && removes.length === before.length
  if (!keepOne || !replacesAll) return [...removes, ...changes]
  const first = changes.findIndex(({ type }) => type === 'insert')
  if (first < 0) return [...changes, ...removes]
  return [
    ...removes.slice(0, -1),
    ...changes.slice(0, first + 1),
    removes.at(-1)!,
    ...changes.slice(first + 1),
  ]
}

/** before를 after로 바꾸는 편집. 이미 있던 항목끼리의 순서 변경은 다루지 않는다. */
export function diffPages(before: readonly Page[], after: readonly Page[]): EditOperation[] {
  const previous = new Map(before.map((page) => [page.id, page]))
  const items = after.flatMap((page) => {
    const from = previous.get(page.id)
    if (!from || from === page) return []
    return (['room', 'furniture'] as const).flatMap((target) =>
      diffList<Item>(
        from[LISTS[target]],
        page[LISTS[target]],
        ({ id }) => ({ target, pageId: page.id, id }),
        ['id'],
      ),
    )
  })
  const pages = diffList(
    before,
    after,
    ({ id }) => ({ target: 'page', pageId: id }),
    ['id', 'rooms', 'furniture'],
    true,
  )
  return [...items, ...pages]
}

/** 드래그처럼 같은 항목을 이어서 바꾼 편집을 하나로 합친다. */
export function appendOperations(
  operations: readonly EditOperation[],
  added: readonly EditOperation[],
): EditOperation[] {
  const result = [...operations]
  for (const operation of added) {
    const last = result.at(-1)
    if (
      last?.type === 'set' &&
      operation.type === 'set' &&
      last.target === operation.target &&
      last.pageId === operation.pageId &&
      last.id === operation.id
    )
      result[result.length - 1] = { ...last, value: { ...last.value, ...operation.value } }
    else result.push(operation)
  }
  return result
}
