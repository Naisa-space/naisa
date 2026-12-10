import { existsSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

import { Box3 } from 'three'
import { beforeAll, describe, expect, it, vi } from 'vitest'

import { FURNITURE_CATALOG } from '../model/catalog'
import { createFurnitureModel } from './createFurnitureModel'

// 모양만 확인하므로 색은 아무 값이나 쓴다.
beforeAll(() => {
  vi.stubGlobal('document', { documentElement: null })
  vi.stubGlobal('getComputedStyle', () => ({ getPropertyValue: () => '#888888' }))
  return () => vi.unstubAllGlobals()
})

describe.each(FURNITURE_CATALOG)('$name', (item) => {
  it.each([
    ['기본 크기', 1],
    ['절반 크기', 0.5],
    ['1.5배 크기', 1.5],
  ])('%s에서 입력한 치수를 지킨다', (_, scale) => {
    const size = {
      width: item.width * scale,
      depth: item.depth * scale,
      height: item.height * scale,
    }
    const model = createFurnitureModel(item.kind, size, '#888888')
    const { min, max } = new Box3().setFromObject(model, true)
    const tolerance = 0.01
    expect(min.x).toBeGreaterThan(-size.width / 2000 - tolerance)
    expect(max.x).toBeLessThan(size.width / 2000 + tolerance)
    expect(min.z).toBeGreaterThan(-size.depth / 2000 - tolerance)
    expect(max.z).toBeLessThan(size.depth / 2000 + tolerance)
    expect(min.y).toBeGreaterThan(-tolerance)
    expect(max.y).toBeLessThan(size.height / 1000 + tolerance)
    expect(max.y).toBeGreaterThan((size.height / 1000) * 0.9)
  })

  it('목록에 보일 이미지가 있다', () => {
    const image = new URL(`../assets/furniture/${item.kind}.webp`, import.meta.url)
    expect(existsSync(fileURLToPath(image))).toBe(true)
  })
})
