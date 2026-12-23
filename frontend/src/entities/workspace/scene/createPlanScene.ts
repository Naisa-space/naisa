import {
  AmbientLight,
  Box3,
  BoxGeometry,
  CanvasTexture,
  Color,
  DirectionalLight,
  type Group,
  HemisphereLight,
  Mesh,
  MeshStandardMaterial,
  type Object3D,
  PlaneGeometry,
  type Raycaster,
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
import { createSunBlockers, SUN_BLOCKER_LAYER } from './createSunBlockers'
import { createWalls, type OpeningMotion } from './createWalls'
import { FURNITURE_TONES, STATUS_TOKEN, tokenColor } from './palette'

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
  /**
   * 채광 보기. 해의 도면 방향(위쪽 0°, 시계 방향)과 고도(°)를 주면 그 방향에서 햇빛을 비추고,
   * 창으로만 빛이 들도록 보이지 않는 벽·천장이 그림자를 드리운다. 비우면 평소 조명으로 돌아간다.
   */
  setSunlight: (sun?: PlanSun) => void
  /**
   * 광선이 닿은 보이는 문·창을 여닫기 시작한다.
   * @returns 문·창에 닿았으면 그 거리(m). 가구와 어느 쪽이 가까운지 비교한다.
   */
  pickOpening: (raycaster: Raycaster) => { distance: number; toggle: () => void } | undefined
  /**
   * 여닫는 중인 문·창을 dt초만큼 움직인다.
   * @returns 아직 움직이는 것이 있는지
   */
  animateOpenings: (dt: number) => boolean
  dispose: () => void
}

/** 문·창이 끝까지 여닫히는 데 걸리는 시간(초) */
const OPENING_DURATION = 0.45

const motionOf = (object: Object3D | null | undefined): OpeningMotion | undefined => {
  for (let part = object; part; part = part.parent)
    if (part.userData.motion) return part.userData.motion as OpeningMotion
  return undefined
}
const valueOf = ({ target, property }: OpeningMotion) =>
  property === 'rotation' ? target.rotation.y : target.position.x
function setValue({ target, property, follower }: OpeningMotion, value: number) {
  if (property === 'rotation') target.rotation.y = value
  else target.position.x = value
  if (follower) follower.target.rotation.y = value * follower.factor
}

export interface PlanSun {
  azimuth: number
  altitude: number
}

const DAYLIGHT = new Color('#fff6e8')
const DUSK = new Color('#ffb36b')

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
  const moving = new Set<OpeningMotion>()

  const models = new Map<string, Group>()
  for (const item of furniture) {
    // 사진으로 넣어 실물 색을 아는 가구는 그 색으로, 나머지는 보유 상태 색으로 칠한다.
    const accent = item.tone
      ? FURNITURE_TONES[item.tone].color
      : tokenColor(STATUS_TOKEN[item.status])
    const model = createFurnitureModel(item.kind, item, accent)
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
  sun.shadow.camera.layers.enable(SUN_BLOCKER_LAYER)
  scene.add(sun, sun.target)
  const sky = new HemisphereLight('#ffffff', '#d8d2c2', 1.7)
  const ambient = new AmbientLight('#ffffff', 0.4)
  scene.add(sky, ambient)
  const normal = {
    position: sun.position.clone(),
    color: sun.color.clone(),
    sun: sun.intensity,
    sky: sky.intensity,
    ambient: ambient.intensity,
  }
  // 채광을 켰을 때만 보인다. 보이지 않는 물체는 그림자도 드리우지 않는다.
  const blockers = createSunBlockers(rooms)
  blockers.visible = false
  scene.add(blockers)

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
    setSunlight(next) {
      blockers.visible = !!next
      if (!next) {
        sun.position.copy(normal.position)
        sun.color.copy(normal.color)
        sun.intensity = normal.sun
        sky.intensity = normal.sky
        ambient.intensity = normal.ambient
        return
      }
      const azimuth = (next.azimuth * Math.PI) / 180
      const altitude = (Math.max(next.altitude, 0) * Math.PI) / 180
      // 도면 위쪽은 -z, 시계 방향으로 돈다.
      const direction = new Vector3(
        Math.sin(azimuth) * Math.cos(altitude),
        Math.sin(altitude),
        -Math.cos(azimuth) * Math.cos(altitude),
      )
      sun.position.copy(center).addScaledVector(direction, radius * 2)
      // 해가 낮을수록 약하고 붉다. 지면 실내는 하늘빛만 남는다.
      const strength = Math.min(1, Math.max(0, next.altitude) / 12)
      sun.intensity = 3.2 * strength
      sun.color.copy(DUSK).lerp(DAYLIGHT, Math.min(1, Math.max(0, next.altitude) / 25))
      sky.intensity = 0.25 + 0.45 * strength
      ambient.intensity = 0.12
    },
    pickOpening(raycaster) {
      // 숨긴 벽의 문·창은 보이지 않으므로 누를 수 없다.
      const targets = walls
        .filter((wall) => wall.visible)
        .flatMap((wall) => (wall.userData.motions as OpeningMotion[]).map(({ target }) => target))
      const hit = raycaster.intersectObjects(targets, true)[0]
      const motion = motionOf(hit?.object)
      if (!hit || !motion) return undefined
      return {
        distance: hit.distance,
        toggle: () => {
          motion.open = !motion.open
          moving.add(motion)
        },
      }
    },
    animateOpenings(dt) {
      for (const motion of moving) {
        const goal = motion.open ? motion.opened : motion.closed
        const step = (Math.abs(motion.opened - motion.closed) * dt) / OPENING_DURATION
        const value = valueOf(motion)
        if (Math.abs(goal - value) <= step) {
          setValue(motion, goal)
          moving.delete(motion)
        } else setValue(motion, value + Math.sign(goal - value) * step)
      }
      return moving.size > 0
    },
    dispose() {
      disposeObject(scene)
      sun.dispose()
    },
  }
}
