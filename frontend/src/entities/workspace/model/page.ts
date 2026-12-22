import type { Page, Workspace } from './types'

export const PAGE_NAME_MAX = 30
/** 서버(WorkspaceDocument.MAX_PAGES)와 같은 한도 */
export const MAX_PAGES = 50
/** 서버(PageContent.NOTE_MAX)와 같은 한도 */
export const PAGE_NOTE_MAX = 1_500

export const createPage = (name: string, base: Partial<Page> = {}): Page => ({
  wallpaper: 'ivory',
  rooms: [],
  furniture: [],
  ...base,
  id: crypto.randomUUID(),
  name: name.slice(0, PAGE_NAME_MAX),
})

/** 비어 있는 다음 번호의 이름 */
export function nextPageName(pages: readonly Page[]): string {
  let number = pages.length + 1
  while (pages.some(({ name }) => name === `페이지 ${number}`)) number++
  return `페이지 ${number}`
}

/** "AI 추천 · 풍수", 이미 있으면 "AI 추천 · 풍수 2"처럼 비어 있는 번호를 붙인다. */
export function suggestionPageName(pages: readonly Page[], topic = '배치'): string {
  const base = `AI 추천 · ${topic}`.slice(0, PAGE_NAME_MAX - 3)
  const taken = new Set(pages.map(({ name }) => name))
  if (!taken.has(base)) return base
  let number = 2
  while (taken.has(`${base} ${number}`)) number++
  return `${base} ${number}`
}

/** 목록과 홈에서 대표로 보여 줄 페이지 */
export const coverPage = ({ pages }: Pick<Workspace, 'pages'>) =>
  pages.find(({ rooms }) => rooms.length > 0)

type LegacyWorkspace = Omit<Workspace, 'pages'> & Pick<Page, 'rooms' | 'furniture' | 'floorPlan'>

/** 페이지가 생기기 전에 저장한 작업은 첫 페이지로 옮긴다. */
export function upgradeWorkspace(saved: Workspace | LegacyWorkspace): Workspace {
  if ('pages' in saved) return saved
  const { rooms, furniture, floorPlan, ...workspace } = saved
  // 다시 읽어도 같은 페이지로 열리도록 ID를 고정한다.
  const page = { ...createPage('페이지 1', { rooms, furniture, floorPlan }), id: workspace.id }
  return { ...workspace, pages: [page] }
}
