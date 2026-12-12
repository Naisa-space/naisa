import {
  type BufferGeometry,
  CylinderGeometry,
  Group,
  Matrix4,
  Mesh,
  MeshStandardMaterial,
  SphereGeometry,
} from 'three'
import { RoundedBoxGeometry } from 'three/addons/geometries/RoundedBoxGeometry.js'
import { mergeGeometries } from 'three/addons/utils/BufferGeometryUtils.js'

import { FURNITURE_CATALOG } from '../model/catalog'
import type { FurnitureKind, Size } from '../model/types'
import { MATERIAL, tokenColor } from './palette'

type Triple = [number, number, number]

/** mm → 월드 단위(m) */
export const toWorld = (mm: number) => mm / 1000

/**
 * 입력 치수를 그대로 지키는 가구 모델. 원점은 바닥 중심이고 정면은 +z다.
 * accentColor에는 가구 분류 토큰의 색을 넘긴다.
 */
/** 합친 부품. 재질은 모델마다 만들고 형상은 같은 종류·크기·색끼리 같이 쓴다. */
interface Part {
  color: string
  geometry: BufferGeometry
}
/**
 * 둥근 상자 같은 부품 형상은 만드는 데 오래 걸린다. 가구 100개도 종류와 크기가 같은 것이 많아
 * 한 번 만든 형상을 다시 쓴다. 크기를 자주 바꾸면 쌓이므로 최근 것만 남긴다.
 */
const parts = new Map<string, Part[]>()
const KEPT_SHAPES = 120
/** 처음 만들 때 분류 색 자리에 넣는 표식. 조립할 때 실제 분류 색으로 바꾼다. */
const ACCENT = 'accent'

/** 여러 가구가 같이 쓰는 형상이면 true. 장면을 정리할 때 버리지 않는다. */
export const isSharedGeometry = (geometry: BufferGeometry) => geometry.userData.shared === true

export function createFurnitureModel(kind: FurnitureKind, size: Size, accentColor: string): Group {
  const group = new Group()
  // 다리·손잡이처럼 두께가 정해진 부품이 튀어나오지 않도록,
  // 기본 크기의 절반보다 작은 쪽은 절반 크기로 만든 뒤 비율로 줄인다.
  const base = FURNITURE_CATALOG.find((item) => item.kind === kind)
  const w = toWorld(Math.max(size.width, (base?.width ?? 0) / 2))
  const d = toWorld(Math.max(size.depth, (base?.depth ?? 0) / 2))
  const h = toWorld(Math.max(size.height, (base?.height ?? 0) / 2))
  group.scale.set(toWorld(size.width) / w, toWorld(size.height) / h, toWorld(size.depth) / d)
  // 형상은 분류 색과 상관없으므로 종류와 크기로만 찾는다.
  const key = [kind, size.width, size.depth, size.height].join(':')
  const known = parts.get(key)
  if (known) {
    // 최근에 쓴 것으로 옮긴다.
    parts.delete(key)
    parts.set(key, known)
    return assemble(group, known, accentColor)
  }
  const accent = ACCENT
  const materials = new Map<string, MeshStandardMaterial>()

  const add = (geometry: BufferGeometry, color: string, [x, y, z]: Triple) => {
    // 합칠 때 색으로 나누기만 하므로 임시 재질에는 색을 기록만 한다.
    const material = materials.get(color) ?? new MeshStandardMaterial()
    material.userData.color = color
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
  const { wood, woodDark, cream, linen, screen, soil, kraft, glass } = MATERIAL

  switch (kind) {
    case 'sofa':
    case 'armchair': {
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
      const cushion = [
        seats > 1 ? -inner / 2 + 0.22 : 0,
        leg + h * 0.44,
        -d / 2 + back + 0.17,
      ] as Triple
      box([Math.min(0.38, inner), Math.min(0.3, h * 0.36), 0.13], cushion, cream, 0.06).rotation.x =
        -0.2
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
    case 'dining':
      legs(h - 0.04, 0.07, 0.036, woodDark)
      box([w - 0.14, 0.07, d - 0.14], [0, h - 0.11, 0], woodDark, 0.01)
      box([w, 0.045, d], [0, h - 0.048, 0], wood, 0.02)
      // 상판 가운데에 깐 러너
      box([w * 0.72, 0.004, d * 0.36], [0, h - 0.004, 0], accent, 0.001)
      for (const side of [-1, 1])
        box([0.03, 0.001, d * 0.36], [side * w * 0.33, h - 0.001, 0], cream, 0.0004)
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
    case 'lamp': {
      // 둥근 모양은 너비에 맞춰 만들고 깊이는 비율로 맞춘다.
      const radius = w / 2
      group.scale.z *= d / w
      tube(radius * 0.72, radius * 0.8, 0.03, [0, 0, 0], woodDark)
      tube(0.014, 0.014, h * 0.8, [0, 0.02, 0], woodDark)
      tube(radius * 0.64, radius, h * 0.2, [0, h * 0.8, 0], accent)
      break
    }
    case 'plant': {
      const pot = h * 0.28
      const radius = w / 2
      group.scale.z *= d / w
      const leafLength = Math.min(radius * 0.4, h * 0.12)
      const greens = [accent, tokenColor('fairgreen'), tokenColor('evergreen')]
      tube(radius * 0.62, radius * 0.46, pot, [0, 0, 0], cream)
      tube(radius * 0.54, radius * 0.54, 0.01, [0, pot - 0.004, 0], soil)
      tube(0.014, 0.02, h * 0.4, [0, pot, 0], woodDark)
      for (let i = 0; i < 13; i++) {
        const angle = i * 2.4
        const level = i / 12
        // 낮은 화분은 잎이 짧아진 만큼 바깥으로 옮긴다.
        const reach = radius * (0.62 - level * 0.42) + (radius * 0.4 - leafLength) * 0.85
        const leaf = add(new SphereGeometry(1, 20, 14), greens[i % 3]!, [
          Math.cos(angle) * reach,
          pot + h * (0.17 + level * 0.43),
          Math.sin(angle) * reach,
        ])
        leaf.scale.set(leafLength, Math.min(h * 0.028, radius * 0.14), radius * 0.22)
        leaf.rotation.set(0, -angle, 0.55 + level * 0.5)
      }
      break
    }
    case 'rug':
      box([w, h, d], [0, 0, 0], accent, 0.006)
      box([w * 0.93, 0.003, d * 0.9], [0, h - 0.001, 0], cream, 0.001)
      break
    case 'nightstand':
    case 'drawer': {
      const leg = Math.min(h * 0.16, 0.12)
      const rows = Math.max(2, Math.round((h - leg) / 0.24))
      const gap = (h - leg - 0.05) / rows
      legs(leg, 0.05, 0.018, woodDark)
      box([w, h - leg, d - 0.03], [0, leg, -0.015], wood, 0.02)
      for (let row = 0; row < rows; row++) {
        const y = leg + 0.02 + gap * row
        box([w - 0.05, gap - 0.015, 0.02], [0, y, d / 2 - 0.028], accent, 0.008)
        box([w * 0.22, 0.016, 0.016], [0, y + gap * 0.5, d / 2 - 0.016], cream, 0.006)
      }
      break
    }
    case 'vanity': {
      const top = h * 0.55
      const drawer = top * 0.22
      const radius = Math.min(w * 0.32, (h - top - 0.04) / 2)
      legs(top - drawer, 0.05, 0.02, woodDark)
      box([w, drawer, d - 0.02], [0, top - drawer, -0.01], wood, 0.02)
      for (const side of [-1, 1]) {
        box(
          [w / 2 - 0.04, drawer - 0.05, 0.018],
          [(side * w) / 4, top - drawer + 0.025, d / 2 - 0.02],
          accent,
          0.008,
        )
        box([0.05, 0.014, 0.01], [(side * w) / 4, top - drawer / 2, d / 2 - 0.006], cream, 0.004)
      }
      // 둥근 거울. 원기둥을 눕혀 정면을 보게 한다.
      const disc = (size: number, thickness: number, z: number, color: string) => {
        const y = h - radius
        add(new CylinderGeometry(size, size, thickness, 48), color, [0, y, z]).rotation.x =
          Math.PI / 2
      }
      box([0.06, h - radius - top, 0.03], [0, top, -d / 2 + 0.04], wood, 0.01)
      disc(radius, 0.03, -d / 2 + 0.04, accent)
      disc(radius * 0.9, 0.01, -d / 2 + 0.056, glass)
      tube(0.022, 0.026, 0.1, [w * 0.36, top, 0], cream)
      tube(0.018, 0.02, 0.07, [w * 0.28, top, 0.04], accent)
      break
    }
    case 'mirror': {
      // 위쪽이 뒤로 기운 거울과 뒤를 받치는 다리
      const lean = Math.atan2(d * 0.5, h)
      const length = (h - 0.04 * Math.sin(lean)) / Math.cos(lean)
      const panel = new Group()
      panel.add(
        box([w, length, 0.035], [0, 0, 0], accent, 0.015),
        box([w - 0.07, length - 0.07, 0.008], [0, 0.035, 0.018], glass, 0.003),
      )
      panel.position.z = d / 2 - 0.02
      panel.rotation.x = -lean
      group.add(panel)
      for (const side of [-1, 1]) {
        const stand = box([0.03, h * 0.82, 0.025], [side * (w / 2 - 0.05), 0, -d * 0.24], wood)
        stand.rotation.x = Math.atan2(d * 0.42, h * 0.82)
        stand.position.y = h * 0.415
      }
      break
    }
    case 'hanger': {
      const rail = h - 0.03
      const clothes = [accent, cream, tokenColor('oilgreen'), kraft, tokenColor('greenlily')]
      const count = Math.max(3, Math.floor((w - 0.2) / 0.12))
      for (const side of [-1, 1]) {
        tube(0.016, 0.016, h - 0.02, [side * (w / 2 - 0.03), 0.02, 0], woodDark)
        box([0.045, 0.035, d], [side * (w / 2 - 0.03), 0, 0], woodDark, 0.015)
      }
      box([w - 0.03, 0.028, 0.028], [0, rail, 0], woodDark, 0.012)
      box([w - 0.06, 0.025, d * 0.7], [0, h * 0.12, 0], wood, 0.01)
      for (let i = 0; i < count; i++) {
        const x = (i - (count - 1) / 2) * 0.12
        const length = h * (0.42 + ((i * 5) % 3) * 0.07)
        tube(0.005, 0.005, 0.07, [x, rail - 0.07, 0], screen)
        box([0.06, length, d * 0.78], [x, rail - 0.06 - length, 0], clothes[i % 5]!, 0.03)
      }
      break
    }
    case 'curtain': {
      const rod = Math.min(0.016, d * 0.2)
      const knob = Math.min(0.028, d / 2)
      const pole = add(new CylinderGeometry(rod, rod, w - 0.04, 24), woodDark, [0, h - 0.03, 0])
      pole.rotation.z = Math.PI / 2
      for (const side of [-1, 1])
        add(new SphereGeometry(knob, 20, 14), woodDark, [side * (w / 2 - knob), h - 0.03, 0])
      // 양쪽으로 걷은 커튼. 주름은 겹친 원기둥으로 만든다.
      const folds = Math.max(3, Math.round((w * 0.3) / 0.09))
      const fold = (w * 0.3) / folds
      for (const side of [-1, 1])
        for (let i = 0; i < folds; i++) {
          const x = side * (w / 2 - 0.06 - fold * (i + 0.5))
          const cloth = tube(fold * 0.62, fold * 0.66, h - 0.06, [x, 0.01, 0], accent)
          cloth.scale.z = (d * 0.377) / (fold * 0.66)
        }
      // 가운데에 비치는 속커튼
      const sheer = w * 0.4 - 0.08
      const sheerFolds = Math.max(4, Math.round(sheer / 0.08))
      for (let i = 0; i < sheerFolds; i++) {
        const radius = sheer / sheerFolds
        const x = -sheer / 2 + radius * (i + 0.5)
        const cloth = tube(radius * 0.6, radius * 0.6, h - 0.07, [x, 0.02, -d * 0.12], linen)
        cloth.scale.z = Math.min(1, (d * 0.2) / (radius * 0.6))
      }
      break
    }
    case 'aircon': {
      box([w, 0.05, d], [0, 0, 0], screen, 0.02)
      box([w * 0.94, h - 0.04, d * 0.9], [0, 0.04, -d * 0.03], linen, 0.06)
      box([w * 0.7, h * 0.5, 0.015], [0, h * 0.08, d * 0.42], accent, 0.007)
      for (const y of [0.68, 0.83]) {
        const radius = Math.min(w * 0.3, h * 0.065)
        const ring = (size: number, z: number, color: string) => {
          add(new CylinderGeometry(size, size, 0.02, 40), color, [0, h * y, z]).rotation.x =
            Math.PI / 2
        }
        ring(radius, d * 0.42, cream)
        ring(radius * 0.8, d * 0.43, screen)
        ring(radius * 0.3, d * 0.44, cream)
      }
      break
    }
    case 'washer': {
      const front = d / 2 - 0.05
      const radius = Math.min(w, h * 0.75) * 0.34
      const ring = (size: number, thickness: number, z: number, color: string) => {
        add(new CylinderGeometry(size, size, thickness, 48), color, [0, h * 0.43, z]).rotation.x =
          Math.PI / 2
      }
      box([w, h, d - 0.05], [0, 0, -0.025], linen, 0.03)
      box([w * 0.94, h * 0.13, 0.014], [0, h * 0.83, front], accent, 0.006)
      box([w * 0.24, h * 0.06, 0.01], [w * 0.28, h * 0.865, front + 0.008], screen, 0.004)
      add(new CylinderGeometry(0.028, 0.028, 0.03, 32), cream, [
        0,
        h * 0.895,
        front + 0.014,
      ]).rotation.x = Math.PI / 2
      ring(radius, 0.04, front + 0.01, cream)
      ring(radius * 0.82, 0.02, front + 0.026, screen)
      ring(radius * 0.68, 0.012, front + 0.034, glass)
      break
    }
    case 'shoerack': {
      const rows = Math.max(2, Math.round(h / 0.36))
      const gap = (h - 0.09) / rows
      box([w, 0.05, d - 0.06], [0, 0, -0.02], woodDark, 0.01)
      box([w, h - 0.05, d - 0.03], [0, 0.05, -0.015], wood, 0.02)
      // 앞으로 기울여 여는 문
      for (let row = 0; row < rows; row++) {
        const y = 0.065 + gap * row
        box([w - 0.04, gap - 0.015, 0.02], [0, y, d / 2 - 0.025], accent, 0.01)
        box([w * 0.3, 0.018, 0.012], [0, y + gap - 0.055, d / 2 - 0.012], cream, 0.005)
      }
      break
    }
    case 'box':
      box([w, h, d], [0, 0, 0], kraft, 0.02)
      box([w * 0.16, 0.004, d * 0.97], [0, h - 0.002, 0], accent, 0.001)
      box([w * 0.16, h * 0.28, 0.004], [0, h * 0.7, d / 2 - 0.001], accent, 0.001)
      break
  }
  const merged = mergeByMaterial(group)
  remember(key, merged)
  return assemble(group, merged, accentColor)
}

/**
 * 같은 재질의 부품을 한 형상으로 합친다. 부품마다 그리면 가구 100개에 그리기 호출이 수백 번이라
 * 시점을 돌리거나 가구를 끌 때 프레임이 떨어진다. 모양과 크기는 그대로다.
 */
function mergeByMaterial(group: Group): Part[] {
  const byColor = new Map<string, BufferGeometry[]>()
  // 거울처럼 기울인 묶음 안의 부품도 있어 가구 기준 위치로 바꿔 합친다.
  group.updateMatrixWorld(true)
  const toGroup = group.matrixWorld.clone().invert()
  const meshes: Mesh[] = []
  group.traverse((part) => {
    if (part instanceof Mesh) meshes.push(part)
  })
  for (const part of meshes) {
    // 원기둥은 인덱스가 있고 둥근 상자는 없어서, 합치기 전에 한 가지로 맞춘다.
    const geometry = part.geometry.index ? part.geometry.toNonIndexed() : part.geometry.clone()
    geometry.applyMatrix4(new Matrix4().multiplyMatrices(toGroup, part.matrixWorld))
    part.geometry.dispose()
    const material = part.material as MeshStandardMaterial
    const color = material.userData.color as string
    material.dispose()
    byColor.set(color, [...(byColor.get(color) ?? []), geometry])
  }
  group.clear()
  return [...byColor].map(([color, geometries]) => {
    const geometry = mergeGeometries(geometries)
    for (const item of geometries) item.dispose()
    geometry.userData.shared = true
    return { color, geometry }
  })
}

function remember(key: string, merged: Part[]) {
  parts.set(key, merged)
  if (parts.size <= KEPT_SHAPES) return
  const [oldest] = parts
  parts.delete(oldest![0])
  // 아직 쓰는 가구가 있을 수 있어 바로 버리지 않는다. 그 가구를 정리할 때 함께 버린다.
  for (const { geometry } of oldest![1]) geometry.userData.shared = false
}

function assemble(group: Group, merged: Part[], accentColor: string): Group {
  for (const { color, geometry } of merged) {
    const material = new MeshStandardMaterial({
      color: color === ACCENT ? accentColor : color,
      roughness: 0.9,
    })
    const mesh = new Mesh(geometry, material)
    mesh.castShadow = mesh.receiveShadow = true
    group.add(mesh)
  }
  return group
}
