import type { FurnitureKind, Opening } from '../model/types'

const images = import.meta.glob<string>('../assets/{furniture,opening}/*.webp', {
  eager: true,
  import: 'default',
})

/** 같은 시점·조명으로 만든 가구 썸네일 */
export const furnitureImage = (kind: FurnitureKind) =>
  images[`../assets/furniture/${kind}.webp`] ?? ''

/** 문과 창. 가구와 같은 시점·조명이다. */
export const openingImage = (type: Opening['type']) =>
  images[`../assets/opening/${type}.webp`] ?? ''
