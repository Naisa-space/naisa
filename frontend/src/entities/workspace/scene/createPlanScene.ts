import {
  AmbientLight,
  Box3,
  BoxGeometry,
  CanvasTexture,
  DirectionalLight,
  type Group,
  HemisphereLight,
  Mesh,
  MeshStandardMaterial,
  type Object3D,
  PlaneGeometry,
  RepeatWrapping,
  Scene,
  ShadowMaterial,
  SRGBColorSpace,
  Vector3,
} from 'three'

import { planBounds, WALL_THICKNESS } from '../lib/geometry'
import type { Furniture, Page } from '../model/types'
import { type Wallpaper, wallpaperOf } from '../model/wallpaper'
import { createFurnitureModel, isSharedGeometry, toWorld } from './createFurnitureModel'
import { createWalls } from './createWalls'
import { STATUS_TOKEN, tokenColor } from './palette'

const FLOOR_THICKNESS = 0.12

export interface PlanScene {
  scene: Scene
  bounds: Box3
  furniture: Map<string, Group>
  /**
   * 카메라 쪽 벽을 숨긴다. direction은 중심에서 카메라를 향하는 방향
   * @returns 숨긴 벽이 바뀌었는지. 숨긴 벽은 그림자를 드리우지 않으므로 그림자를 다시 그려야 한다.
   */
  hideNearWalls: (direction: Vector3) => boolean
  /** 장면을 다시 만들지 않고 벽 색만 바꾼다. */
  setWallpaper: (wallpaper: Wallpaper) => void
  dispose: () => void
}

/** 부품이 속한 가구 ID. 부품이 여러 겹으로 묶여 있어도 찾는다. */
export function furnitureIdOf(part: Object3D | null | undefined): string | undefined {
  for (let object = part; object; object = object.parent)
    if (object.userData.furnitureId) return object.userData.furnitureId as string
  return undefined
}

/** 나무 마루 느낌의 옅은 줄눈 */
function floorTexture(): CanvasTexture {
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 256
  const context = canvas.getContext('2d')!
  context.fillStyle = tokenColor('aloewash')
  context.fillRect(0, 0, 256, 256)
  for (let row = 0; row < 4; row++)
    for (let part = 0; part < 2; part++) {
      context.fillStyle = `rgb(160 125 80 / ${18 + ((row * 3 + part * 5) % 4) * 5}%)`
      context.fillRect((row % 2) * 64 + part * 128, row * 64, 127, 63)
      context.fillRect((row % 2) * 64 + part * 128 - 256, row * 64, 127, 63)
    }
  const texture = new CanvasTexture(canvas)
  texture.wrapS = texture.wrapT = RepeatWrapping
  texture.colorSpace = SRGBColorSpace
  texture.anisotropy = 8
  return texture
}

export function positionFurniture(model: Object3D, item: Furniture) {
  model.position.set(toWorld(item.x), item.kind === 'rug' ? 0.001 : 0.002, toWorld(item.z))
  model.rotation.y = (-item.rotation * Math.PI) / 180
}

export function disposeObject(root: Object3D) {
  root.traverse((object) => {
    if (!(object instanceof Mesh)) return
    // 여러 가구가 같이 쓰는 형상은 남겨 둔다. 다음 장면에서 다시 쓴다.
    if (!isSharedGeometry(object.geometry)) object.geometry.dispose()
    for (const material of [object.material].flat()) {
      if (material instanceof MeshStandardMaterial) material.map?.dispose()
      material.dispose()
    }
  })
}

/** 저장된 배치로 3D 장면을 만든다. 편집 캔버스와 미리보기가 같은 장면을 쓴다. */
export function createPlanScene({
  rooms,
  furniture,
  wallpaper,
}: Pick<Page, 'rooms' | 'furniture' | 'wallpaper'>): PlanScene {
  const scene = new Scene()
  const plan = planBounds(rooms)
  const height = Math.max(...rooms.map((room) => room.height))
  const bounds = new Box3(
    new Vector3(toWorld(plan.left - WALL_THICKNESS), 0, toWorld(plan.top - WALL_THICKNESS)),
    new Vector3(
      toWorld(plan.right + WALL_THICKNESS),
      toWorld(height),
      toWorld(plan.bottom + WALL_THICKNESS),
    ),
  )
  const center = bounds.getCenter(new Vector3())
  const radius = bounds.getSize(new Vector3()).length() / 2

  for (const room of rooms) {
    const map = floorTexture()
    map.repeat.set(toWorld(room.width) / 1.8, toWorld(room.depth) / 0.72)
    const floor = new Mesh(
      new BoxGeometry(
        toWorld(room.width + WALL_THICKNESS * 2),
        FLOOR_THICKNESS,
        toWorld(room.depth + WALL_THICKNESS * 2),
      ),
      new MeshStandardMaterial({ map, roughness: 0.9 }),
    )
    floor.position.set(
      toWorld(room.x + room.width / 2),
      -FLOOR_THICKNESS / 2,
      toWorld(room.z + room.depth / 2),
    )
    floor.receiveShadow = floor.castShadow = true
    scene.add(floor)
  }

  const walls = createWalls(rooms, tokenColor(wallpaperOf(wallpaper).token))
  scene.add(...walls)

  const models = new Map<string, Group>()
  for (const item of furniture) {
    const model = createFurnitureModel(item.kind, item, tokenColor(STATUS_TOKEN[item.status]))
    model.userData.furnitureId = item.id
    positionFurniture(model, item)
    models.set(item.id, model)
    scene.add(model)
  }

  // 좌측 상단에서 들어오는 부드러운 조명
  const sun = new DirectionalLight('#fff6e8', 2)
  sun.position.copy(center).addScaledVector(new Vector3(-0.35, 1.25, 0.75), radius * 2)
  sun.target.position.copy(center)
  sun.castShadow = true
  sun.shadow.mapSize.set(2048, 2048)
  sun.shadow.radius = 4
  sun.shadow.normalBias = 0.03
  const range = radius * 1.2
  Object.assign(sun.shadow.camera, { left: -range, right: range, top: range, bottom: -range })
  sun.shadow.camera.far = radius * 6
  scene.add(sun, sun.target)
  scene.add(new HemisphereLight('#ffffff', '#d8d2c2', 1.7), new AmbientLight('#ffffff', 0.4))

  const ground = new Mesh(
    new PlaneGeometry(radius * 12, radius * 12),
    new ShadowMaterial({ opacity: 0.1 }),
  )
  ground.rotation.x = -Math.PI / 2
  ground.position.set(center.x, -FLOOR_THICKNESS - 0.001, center.z)
  ground.receiveShadow = true
  scene.add(ground)

  return {
    scene,
    bounds,
    furniture: models,
    hideNearWalls(direction) {
      let changed = false
      for (const wall of walls) {
        const visible = direction.dot(wall.userData.normal as Vector3) < 0.05
        changed ||= wall.visible !== visible
        wall.visible = visible
      }
      return changed
    },
    setWallpaper(next) {
      const color = tokenColor(wallpaperOf(next).token)
      for (const wall of walls)
        wall.traverse((part) => {
          if (part instanceof Mesh && part.userData.wallpaper)
            (part.material as MeshStandardMaterial).color.set(color)
        })
    },
    dispose() {
      disposeObject(scene)
      sun.dispose()
    },
  }
}
