import type { FurnitureStatus, FurnitureTone } from '../model/types'

/** 디자인 토큰(CSS 변수)을 Three.js 색으로 쓴다. 색을 여기서 새로 정하지 않는다. */
export const tokenColor = (name: string) =>
  getComputedStyle(document.documentElement).getPropertyValue(`--color-${name}`).trim()

export const STATUS_TOKEN: Record<FurnitureStatus, string> = {
  OWNED: 'darkivy',
  PLANNED: 'beechnut',
  DISPOSAL: 'tea',
}

/**
 * 사진으로 넣은 가구의 실물 색. 토큰에 없는 실물 재질이라 여기서 정한다.
 * 사진 색을 그대로 쓰지 않고 12단계로 묶어, 어떤 사진이든 화면의 차분한 색감 안에 들어오게 한다.
 */
export const FURNITURE_TONES: Record<FurnitureTone, { label: string; color: string }> = {
  white: { label: '화이트', color: '#f4f2ee' },
  ivory: { label: '아이보리', color: '#ece4d2' },
  beige: { label: '베이지', color: '#d8c8ad' },
  lightwood: { label: '밝은 나무', color: '#d9bb8f' },
  wood: { label: '나무', color: '#b08658' },
  darkwood: { label: '짙은 나무', color: '#6f4e35' },
  gray: { label: '그레이', color: '#a7a9a6' },
  charcoal: { label: '차콜', color: '#4b4f4d' },
  black: { label: '블랙', color: '#2b2d2c' },
  green: { label: '그린', color: '#6f8a6e' },
  blue: { label: '블루', color: '#6f86a0' },
  pink: { label: '핑크', color: '#d9aaa4' },
}

/** 토큰에 없는 실물 재질(나무·종이)의 색 */
export const MATERIAL = {
  linen: '#f3f1eb',
  wood: '#c9a77c',
  woodDark: '#9d7d58',
  cream: '#f1eadb',
  screen: '#3a3f3c',
  soil: '#6d5a48',
  kraft: '#d5b183',
  glass: '#dfeaea',
  /** 콘센트 덮개(흰 플라스틱) */
  outlet: '#fbfaf7',
} as const
