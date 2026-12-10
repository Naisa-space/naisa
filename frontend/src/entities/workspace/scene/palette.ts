import type { FurnitureStatus } from '../model/types'

/** 디자인 토큰(CSS 변수)을 Three.js 색으로 쓴다. 색을 여기서 새로 정하지 않는다. */
export const tokenColor = (name: string) =>
  getComputedStyle(document.documentElement).getPropertyValue(`--color-${name}`).trim()

export const STATUS_TOKEN: Record<FurnitureStatus, string> = {
  OWNED: 'darkivy',
  PLANNED: 'beechnut',
  DISPOSAL: 'tea',
}

/** 토큰에 없는 실물 재질(나무·종이·벽)의 색 */
export const MATERIAL = {
  wall: '#f3f1eb',
  wood: '#c9a77c',
  woodDark: '#9d7d58',
  cream: '#f1eadb',
  screen: '#3a3f3c',
  soil: '#6d5a48',
  kraft: '#d5b183',
  glass: '#dfeaea',
} as const
