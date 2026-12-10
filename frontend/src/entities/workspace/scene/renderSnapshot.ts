import { type Box3, OrthographicCamera, PCFShadowMap, Vector3, WebGLRenderer } from 'three'

import type { Workspace } from '../model/types'
import { createPlanScene } from './createPlanScene'

export type SnapshotView = 'diagonal' | 'left' | 'right' | 'back' | 'front' | 'top'

/** 중심에서 카메라를 향하는 방향. 옆에서 볼 때도 살짝 내려다봐야 가구가 구분된다. */
const DIRECTION: Record<SnapshotView, [number, number, number]> = {
  diagonal: [1, 0.95, 1.15],
  left: [-1, 0.5, 0],
  right: [1, 0.5, 0],
  back: [0, 0.5, -1],
  front: [0, 0.5, 1],
  top: [0, 1, 0],
}

let sharedRenderer: WebGLRenderer | undefined

/** 미리보기가 여러 개여도 WebGL 컨텍스트는 하나만 쓴다. */
function getRenderer() {
  if (!sharedRenderer) {
    sharedRenderer = new WebGLRenderer({
      antialias: true,
      alpha: true,
      preserveDrawingBuffer: true,
    })
    sharedRenderer.shadowMap.enabled = true
    sharedRenderer.shadowMap.type = PCFShadowMap
  }
  return sharedRenderer
}

function fitCamera(camera: OrthographicCamera, bounds: Box3, aspect: number) {
  camera.updateMatrixWorld()
  let halfWidth = 0
  let halfHeight = 0
  for (const x of [bounds.min.x, bounds.max.x])
    for (const y of [bounds.min.y, bounds.max.y])
      for (const z of [bounds.min.z, bounds.max.z]) {
        const point = camera.worldToLocal(new Vector3(x, y, z))
        halfWidth = Math.max(halfWidth, Math.abs(point.x))
        halfHeight = Math.max(halfHeight, Math.abs(point.y))
      }
  const half = Math.max(halfHeight, halfWidth / aspect) * 1.08
  Object.assign(camera, { left: -half * aspect, right: half * aspect, top: half, bottom: -half })
  camera.updateProjectionMatrix()
}

/** 저장된 배치를 정해진 시점에서 그려 canvas에 옮긴다. */
export function renderSnapshot(
  canvas: HTMLCanvasElement,
  workspace: Pick<Workspace, 'rooms' | 'furniture'>,
  view: SnapshotView,
) {
  const ratio = Math.min(window.devicePixelRatio, 2)
  const width = Math.round(canvas.clientWidth * ratio)
  const height = Math.round(canvas.clientHeight * ratio)
  if (!width || !height || !workspace.rooms.length) return

  const renderer = getRenderer()
  const plan = createPlanScene(workspace)
  const center = plan.bounds.getCenter(new Vector3())
  const direction = new Vector3(...DIRECTION[view]).normalize()
  const camera = new OrthographicCamera(-1, 1, 1, -1, 0.1, 200)
  if (view === 'top') camera.up.set(0, 0, -1)
  camera.position.copy(center).addScaledVector(direction, 60)
  camera.lookAt(center)
  fitCamera(camera, plan.bounds, width / height)
  plan.hideNearWalls(direction)

  renderer.setSize(width, height, false)
  renderer.render(plan.scene, camera)
  canvas.width = width
  canvas.height = height
  canvas.getContext('2d')!.drawImage(renderer.domElement, 0, 0)
  plan.dispose()
}
