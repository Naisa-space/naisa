import {
  DirectionalLight,
  Mesh,
  type MeshBasicMaterial,
  type MeshStandardMaterial,
  type Object3D,
  Vector3,
} from 'three'
import { beforeAll, expect, it, vi } from 'vitest'

import { createSamplePlan } from '../model/sample'
import type { Room } from '../model/types'
import { createPlanScene } from './createPlanScene'
import { createSunBlockers } from './createSunBlockers'

const COLORS: Record<string, string> = {
  '--color-wall-ivory': '#f5f0e6',
  '--color-wall-sky': '#cfe0ec',
}

beforeAll(() => {
  const context = { fillRect: () => undefined }
  vi.stubGlobal('document', {
    documentElement: null,
    createElement: () => ({ getContext: () => context }),
  })
  vi.stubGlobal('getComputedStyle', () => ({
    getPropertyValue: (name: string) => COLORS[name] ?? '#888888',
  }))
  return () => vi.unstubAllGlobals()
})

const colors = (root: Object3D) => {
  const result: string[] = []
  root.traverse((part) => {
    if (part instanceof Mesh)
      result.push((part.material as MeshStandardMaterial).color?.getHexString())
  })
  return result
}

it('숨긴 벽이 바뀔 때만 알려 그림자를 다시 그리게 한다', () => {
  const { rooms, furniture } = createSamplePlan()
  const plan = createPlanScene({ rooms, furniture, wallpaper: 'ivory' })
  const south = new Vector3(0, 0.6, 1).normalize()
  expect(plan.hideNearWalls(south)).toBe(true)
  // 조금 돌려도 숨긴 벽이 같으면 그림자는 그대로다.
  expect(plan.hideNearWalls(new Vector3(0.05, 0.6, 1).normalize())).toBe(false)
  expect(plan.hideNearWalls(new Vector3(0, 0.6, -1).normalize())).toBe(true)
})

it('벽지를 바꾸면 장면을 다시 만든 것과 같은 색이 된다', () => {
  const { rooms, furniture } = createSamplePlan()
  const plan = createPlanScene({ rooms, furniture, wallpaper: 'ivory' })
  plan.setWallpaper('sky')
  const rebuilt = createPlanScene({ rooms, furniture, wallpaper: 'sky' })
  expect(colors(plan.scene)).toEqual(colors(rebuilt.scene))
  expect(colors(plan.scene)).toContain('cfe0ec')
  expect(colors(plan.scene)).not.toContain('f5f0e6')
})

it('채광을 켜면 해 쪽에서 비추고, 끄면 평소 조명으로 돌아간다', () => {
  const { rooms, furniture } = createSamplePlan()
  const plan = createPlanScene({ rooms, furniture, wallpaper: 'ivory' })
  const light = plan.scene.children.find((child) => child instanceof DirectionalLight)!
  const blockers = plan.scene.getObjectByName('sun-blockers')!
  const before = light.position.clone()
  const center = plan.bounds.getCenter(new Vector3())
  expect(blockers.visible).toBe(false)
  // 화면 카메라(0번 층)에는 그려지지 않고 그림자 카메라만 막이를 본다.
  const pieces = blockers.children
  expect(pieces.length).toBeGreaterThan(0)
  expect(pieces.every((piece) => !piece.layers.isEnabled(0))).toBe(true)
  expect(pieces.every((piece) => piece.layers.test(light.shadow.camera.layers))).toBe(true)

  // 도면 아래쪽(남쪽, 180°)에서 30° 높이로 비추면 빛은 +z 쪽, 위에서 온다.
  plan.setSunlight({ azimuth: 180, altitude: 30 })
  const toSun = light.position.clone().sub(center).normalize()
  expect(blockers.visible).toBe(true)
  expect(toSun.z).toBeCloseTo(Math.cos(Math.PI / 6), 5)
  expect(toSun.y).toBeCloseTo(0.5, 5)
  expect(Math.abs(toSun.x)).toBeLessThan(1e-6)
  expect(light.intensity).toBeGreaterThan(0)

  plan.setSunlight({ azimuth: 270, altitude: -5 })
  expect(light.intensity).toBe(0)

  plan.setSunlight(undefined)
  expect(blockers.visible).toBe(false)
  expect(light.position.equals(before)).toBe(true)
})

it('보이지 않는 벽은 창 자리만 비우고 그림자만 드리운다', () => {
  const room: Room = {
    id: 'room',
    name: '거실',
    x: 0,
    z: 0,
    width: 4000,
    depth: 3000,
    height: 2300,
    openings: [
      { type: 'window', wall: 'south', offset: 1000, width: 1800 },
      { type: 'door', wall: 'east', offset: 500, width: 900 },
    ],
  }
  const blockers = createSunBlockers([room])
  const meshes = blockers.children as Mesh[]

  // 천장 1 + 창 없는 벽 3개(문도 막음) + 창 있는 벽(창 왼쪽·창 아래·창 위·창 오른쪽) 4
  expect(meshes).toHaveLength(8)
  expect(meshes.every((mesh) => mesh.castShadow && !mesh.receiveShadow)).toBe(true)
  const material = meshes[0]!.material as MeshBasicMaterial
  expect(material.colorWrite).toBe(false)
})
