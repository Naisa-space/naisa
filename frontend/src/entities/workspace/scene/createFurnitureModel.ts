import {
  type BufferGeometry,
  CylinderGeometry,
  Group,
  Mesh,
  MeshStandardMaterial,
  SphereGeometry,
} from 'three'
import { RoundedBoxGeometry } from 'three/addons/geometries/RoundedBoxGeometry.js'

import type { FurnitureKind, Size } from '../model/types'
import { MATERIAL, tokenColor } from './palette'

type Triple = [number, number, number]

/** mm → 월드 단위(m) */
export const toWorld = (mm: number) => mm / 1000

/**
 * 입력 치수를 그대로 지키는 가구 모델. 원점은 바닥 중심이고 정면은 +z다.
 * accent에는 가구 분류 토큰의 색을 넘긴다.
 */
export function createFurnitureModel(kind: FurnitureKind, size: Size, accent: string): Group {
  const group = new Group()
  const w = toWorld(size.width)
  const d = toWorld(size.depth)
  const h = toWorld(size.height)
  const materials = new Map<string, MeshStandardMaterial>()

  const add = (geometry: BufferGeometry, color: string, [x, y, z]: Triple) => {
    const material = materials.get(color) ?? new MeshStandardMaterial({ color, roughness: 0.9 })
    materials.set(color, material)
    const mesh = new Mesh(geometry, material)
    mesh.position.set(x, y, z)
    mesh.castShadow = mesh.receiveShadow = true
    group.add(mesh)
    return mesh
  }
  /** 위치의 y는 부품 바닥면 높이 */
  const box = ([bw, bh, bd]: Triple, [x, y, z]: Triple, color: string, radius = 0.02) => {
    const safeRadius = Math.min(radius, bw / 2.01, bh / 2.01, bd / 2.01)
    return add(new RoundedBoxGeometry(bw, bh, bd, 4, safeRadius), color, [x, y + bh / 2, z])
  }
  const tube = (top: number, bottom: number, th: number, [x, y, z]: Triple, color: string) =>
    add(new CylinderGeometry(top, bottom, th, 32), color, [x, y + th / 2, z])
  const legs = (height: number, inset: number, radius: number, color: string) => {
    for (const sx of [-1, 1])
      for (const sz of [-1, 1])
        tube(radius, radius * 0.75, height, [sx * (w / 2 - inset), 0, sz * (d / 2 - inset)], color)
  }
  const { wood, woodDark, cream, screen, soil, kraft } = MATERIAL

  switch (kind) {
    case 'sofa': {
      const leg = h * 0.12
      const arm = Math.min(w * 0.1, 0.2)
      const back = d * 0.26
      const inner = w - arm * 2
      const seats = Math.max(1, Math.round(inner / 0.65))
      legs(leg, 0.08, 0.025, wood)
      box([w, h * 0.28, d], [0, leg, 0], accent, 0.05)
      box([w, h - leg, back], [0, leg, -d / 2 + back / 2], accent, 0.08)
      for (const side of [-1, 1])
        box([arm, h * 0.56, d], [side * (w / 2 - arm / 2), leg, 0], accent, 0.07)
      for (let i = 0; i < seats; i++) {
        const seat = inner / seats
        const x = -inner / 2 + seat * (i + 0.5)
        box([seat - 0.01, h * 0.2, d - back - 0.01], [x, leg + h * 0.24, back / 2], accent, 0.05)
        box([seat - 0.02, h * 0.4, 0.14], [x, leg + h * 0.4, -d / 2 + back + 0.05], accent, 0.06)
      }
      const cushion = [-inner / 2 + 0.22, leg + h * 0.44, -d / 2 + back + 0.17] as Triple
      box([0.38, 0.3, 0.13], cushion, cream, 0.06).rotation.x = -0.2
      break
    }
    case 'bed': {
      const head = 0.08
      box([w, h, head], [0, 0, -d / 2 + head / 2], wood, 0.04)
      box([w, h * 0.28, d - head], [0, 0, head / 2], wood, 0.03)
      box([w * 0.97, h * 0.24, d - head - 0.04], [0, h * 0.26, head / 2], cream, 0.07)
      box([w * 0.99, h * 0.16, d * 0.62], [0, h * 0.37, d * 0.18], accent, 0.06)
      const pillow: Triple = [Math.min(w * 0.42, 0.65), h * 0.13, 0.36]
      for (const side of w > 1.2 ? [-1, 1] : [0])
        box(pillow, [side * w * 0.24, h * 0.48, -d / 2 + head + 0.25], MATERIAL.linen, 0.06)
      break
    }
    case 'table':
      legs(h - 0.04, 0.09, 0.028, woodDark)
      box([w, 0.05, d], [0, h - 0.05, 0], accent, 0.025)
      break
    case 'desk': {
      const drawerX = w / 2 - w * 0.15 - 0.01
      box([w, 0.04, d], [0, h - 0.04, 0], wood, 0.015)
      box([0.04, h - 0.04, d * 0.92], [-w / 2 + 0.04, 0, 0], wood, 0.01)
      box([w * 0.3, h - 0.04, d * 0.92], [drawerX, 0, 0], accent, 0.02)
      for (let i = 0; i < 3; i++) {
        const y = 0.03 + (i * (h - 0.08)) / 3
        box([w * 0.27, (h - 0.12) / 3, 0.02], [drawerX, y, d * 0.46], cream, 0.01)
      }
      break
    }
    case 'chair':
      legs(h * 0.52, 0.05, 0.02, wood)
      box([w, h * 0.09, d], [0, h * 0.48, 0], accent, 0.04)
      box([w * 0.94, h * 0.4, 0.06], [0, h * 0.6, -d / 2 + 0.03], accent, 0.03)
      break
    case 'wardrobe': {
      const doors = Math.max(2, Math.round(w / 0.5))
      const door = w / doors
      box([w, h, d - 0.03], [0, 0, -0.015], wood, 0.02)
      for (let i = 0; i < doors; i++) {
        const x = -w / 2 + door * (i + 0.5)
        const handleX = x + (i % 2 ? -1 : 1) * (door / 2 - 0.05)
        box([door - 0.015, h - 0.12, 0.025], [x, 0.08, d / 2 - 0.025], accent, 0.012)
        box([0.016, 0.22, 0.012], [handleX, h * 0.45, d / 2 - 0.008], cream, 0.005)
      }
      break
    }
    case 'shelf': {
      const rows = Math.max(2, Math.round(h / 0.4))
      const gap = (h - 0.03) / rows
      const books = [cream, tokenColor('greenlily'), kraft, tokenColor('oilgreen')]
      box([w, h, 0.02], [0, 0, -d / 2 + 0.01], wood, 0.005)
      for (const side of [-1, 1]) box([0.03, h, d], [side * (w / 2 - 0.015), 0, 0], accent, 0.01)
      for (let row = 0; row <= rows; row++) box([w, 0.03, d], [0, gap * row, 0], accent, 0.01)
      for (let row = 0; row < rows; row++)
        for (let i = 0; i < 4; i++) {
          const x = (row % 2 ? 1 : -1) * (w / 2 - 0.08 - i * 0.052)
          const height = gap * (0.55 + ((i * 7 + row * 3) % 4) * 0.06)
          box([0.045, height, d * 0.6], [x, gap * row + 0.03, 0.02], books[(i + row) % 4]!, 0.006)
        }
      break
    }
    case 'tv': {
      const stand = h * 0.36
      box([w, stand, d - 0.01], [0, 0, -0.005], wood, 0.03)
      for (const i of [-1, 0, 1]) {
        const front: Triple = [(i * (w - 0.02)) / 3, stand * 0.14, d / 2 - 0.008]
        box([w / 3 - 0.03, stand * 0.72, 0.016], front, accent, 0.007)
      }
      box([w * 0.2, 0.06, d * 0.5], [0, stand, 0], screen, 0.01)
      box([w * 0.84, h - stand - 0.05, 0.05], [0, stand + 0.05, 0], screen, 0.02)
      break
    }
    case 'fridge':
      box([w, h, d - 0.05], [0, 0, -0.025], cream, 0.03)
      for (const side of [-1, 1]) {
        box([w / 2 - 0.01, h * 0.58, 0.05], [(side * w) / 4, h * 0.41, d / 2 - 0.025], accent)
        box([w / 2 - 0.01, h * 0.38, 0.05], [(side * w) / 4, h * 0.02, d / 2 - 0.025], cream)
      }
      break
    case 'lamp':
      tube(w * 0.36, w * 0.4, 0.03, [0, 0, 0], woodDark)
      tube(0.014, 0.014, h * 0.8, [0, 0.02, 0], woodDark)
      tube(w * 0.32, w / 2, h * 0.2, [0, h * 0.8, 0], accent)
      break
    case 'plant': {
      const pot = h * 0.28
      const radius = Math.min(w, d) / 2
      const greens = [accent, tokenColor('fairgreen'), tokenColor('evergreen')]
      tube(radius * 0.62, radius * 0.46, pot, [0, 0, 0], cream)
      tube(radius * 0.54, radius * 0.54, 0.01, [0, pot - 0.004, 0], soil)
      tube(0.014, 0.02, h * 0.4, [0, pot, 0], woodDark)
      for (let i = 0; i < 13; i++) {
        const angle = i * 2.4
        const level = i / 12
        const reach = radius * (0.62 - level * 0.42)
        const leaf = add(new SphereGeometry(1, 20, 14), greens[i % 3]!, [
          Math.cos(angle) * reach,
          pot + h * (0.17 + level * 0.43),
          Math.sin(angle) * reach,
        ])
        leaf.scale.set(radius * 0.4, h * 0.028, radius * 0.22)
        leaf.rotation.set(0, -angle, 0.55 + level * 0.5)
      }
      break
    }
    case 'rug':
      box([w, h, d], [0, 0, 0], accent, 0.006)
      box([w * 0.93, 0.003, d * 0.9], [0, h - 0.001, 0], cream, 0.001)
      break
    case 'box':
      box([w, h, d], [0, 0, 0], kraft, 0.02)
      box([w * 0.16, 0.004, d * 0.97], [0, h - 0.002, 0], accent, 0.001)
      box([w * 0.16, h * 0.28, 0.004], [0, h * 0.7, d / 2 - 0.001], accent, 0.001)
      break
  }
  return group
}
