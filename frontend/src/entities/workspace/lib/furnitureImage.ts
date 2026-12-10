import type { FurnitureKind } from '../model/types'

const images = import.meta.glob<string>('../assets/furniture/*.webp', {
  eager: true,
  import: 'default',
})

/** 같은 시점·조명으로 만든 가구 썸네일 */
export const furnitureImage = (kind: FurnitureKind) =>
  images[`../assets/furniture/${kind}.webp`] ?? ''
