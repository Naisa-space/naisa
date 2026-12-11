import { Mesh, type MeshStandardMaterial, type Object3D } from 'three'
import { beforeAll, expect, it, vi } from 'vitest'

import { createSamplePlan } from '../model/sample'
import { createPlanScene } from './createPlanScene'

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

it('벽지를 바꾸면 장면을 다시 만든 것과 같은 색이 된다', () => {
  const { rooms, furniture } = createSamplePlan()
  const plan = createPlanScene({ rooms, furniture, wallpaper: 'ivory' })
  plan.setWallpaper('sky')
  const rebuilt = createPlanScene({ rooms, furniture, wallpaper: 'sky' })
  expect(colors(plan.scene)).toEqual(colors(rebuilt.scene))
  expect(colors(plan.scene)).toContain('cfe0ec')
  expect(colors(plan.scene)).not.toContain('f5f0e6')
})
