import { existsSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

import { Box3, type Group, Mesh, type MeshStandardMaterial } from 'three'
import { beforeAll, describe, expect, it, vi } from 'vitest'

import { FURNITURE_CATALOG } from '../model/catalog'
import { createFurnitureModel, isSharedGeometry } from './createFurnitureModel'
import { furnitureIdOf } from './createPlanScene'

// 모양만 확인하므로 색은 아무 값이나 쓴다.
beforeAll(() => {
  vi.stubGlobal('document', { documentElement: null })
  vi.stubGlobal('getComputedStyle', () => ({ getPropertyValue: () => '#888888' }))
  return () => vi.unstubAllGlobals()
})

describe('형상 재사용', () => {
  const geometries = (model: Group) =>
    model.children.flatMap((part) => (part instanceof Mesh ? [part.geometry] : []))
  const colors = (model: Group) =>
    model.children.flatMap((part) =>
      part instanceof Mesh ? [(part.material as MeshStandardMaterial).color.getHexString()] : [],
    )

  it('종류와 크기가 같으면 분류 색이 달라도 형상을 같이 쓰고, 재질은 따로 만든다', () => {
    const [sofa] = FURNITURE_CATALOG
    const owned = createFurnitureModel(sofa!.kind, sofa!, '#2f5d50')
    const disposal = createFurnitureModel(sofa!.kind, sofa!, '#c0392b')
    expect(geometries(disposal)).toEqual(geometries(owned))
    expect(geometries(owned).every(isSharedGeometry)).toBe(true)
    expect(colors(owned)).toContain('2f5d50')
    expect(colors(disposal)).toContain('c0392b')
    expect(colors(owned)).not.toContain('c0392b')
    const [mesh] = owned.children as Mesh[]
    expect(mesh!.material).not.toBe((disposal.children[0] as Mesh).material)
  })

  it('크기가 다르면 형상을 따로 만든다', () => {
    const [sofa] = FURNITURE_CATALOG
    const base = createFurnitureModel(sofa!.kind, sofa!, '#2f5d50')
    const resized = createFurnitureModel(sofa!.kind, { ...sofa!, width: 1800 }, '#2f5d50')
    expect(geometries(resized)).not.toEqual(geometries(base))
  })
})

describe.each(FURNITURE_CATALOG)('$name', (item) => {
  it.each([
    ['기본 크기', [1, 1, 1]],
    ['절반 크기', [0.5, 0.5, 0.5]],
    ['1.5배 크기', [1.5, 1.5, 1.5]],
    ['너비만 절반', [0.5, 1, 1]],
    ['깊이만 절반', [1, 0.5, 1]],
    ['높이만 절반', [1, 1, 0.5]],
    ['너비만 두 배', [2, 1, 1]],
    ['깊이만 두 배', [1, 2, 1]],
    ['높이만 두 배', [1, 1, 2]],
    ['넓고 낮을 때', [4, 4, 0.5]],
    ['좁고 깊고 높을 때', [0.5, 4, 2.2]],
    ['너비만 아주 좁을 때', [0.02, 1, 1]],
    ['깊이만 아주 얕을 때', [1, 0.02, 1]],
    ['높이만 아주 낮을 때', [1, 1, 0.02]],
  ])('%s에서 입력한 치수를 지킨다', (_, [width, depth, height]) => {
    // 입력 칸은 10mm부터 받는다.
    const size = {
      width: Math.max(10, item.width * width!),
      depth: Math.max(10, item.depth * depth!),
      height: Math.max(10, item.height * height!),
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
    expect(max.y).toBeGreaterThan((size.height / 1000) * 0.85)
    // 2D에 그린 자리보다 눈에 띄게 작아도 안 된다.
    expect(max.x - min.x).toBeGreaterThan((size.width / 1000) * 0.75)
    expect(max.z - min.z).toBeGreaterThan((size.depth / 1000) * 0.75)
  })

  it('같은 재질의 부품은 한 메시로 그린다', () => {
    const model = createFurnitureModel(item.kind, item, '#888888')
    const meshes = model.children.filter((part): part is Mesh => part instanceof Mesh)
    expect(meshes.length).toBeGreaterThan(0)
    expect(new Set(meshes.map(({ material }) => material)).size).toBe(meshes.length)
    for (const { geometry } of meshes)
      expect(geometry.getAttribute('position').count).toBeGreaterThan(0)
  })

  it('어느 부품을 눌러도 가구를 찾는다', () => {
    const model = createFurnitureModel(item.kind, item, '#888888')
    model.userData.furnitureId = 'furniture-1'
    model.traverse((part) => expect(furnitureIdOf(part)).toBe('furniture-1'))
  })

  it('목록에 보일 이미지가 있다', () => {
    const image = new URL(`../assets/furniture/${item.kind}.webp`, import.meta.url)
    expect(existsSync(fileURLToPath(image))).toBe(true)
  })
})
