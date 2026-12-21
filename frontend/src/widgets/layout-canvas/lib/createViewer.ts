import {
  type Box3,
  BoxGeometry,
  EdgesGeometry,
  GridHelper,
  Group,
  Mesh,
  MeshBasicMaterial,
  PCFShadowMap,
  PerspectiveCamera,
  Plane,
  Raycaster,
  Vector2,
  Vector3,
  WebGLRenderer,
} from 'three'
import { OrbitControls } from 'three/addons/controls/OrbitControls.js'
import { LineMaterial } from 'three/addons/lines/LineMaterial.js'
import { LineSegments2 } from 'three/addons/lines/LineSegments2.js'
import { LineSegmentsGeometry } from 'three/addons/lines/LineSegmentsGeometry.js'

import type { Furniture, Room, Wallpaper } from '@/entities/workspace'
import {
  createPlanScene,
  furnitureIdOf,
  type PlanScene,
  type PlanSun,
  positionFurniture,
  tokenColor,
  toWorld,
} from '@/entities/workspace/scene'

export interface ViewerState {
  rooms: Room[]
  furniture: Furniture[]
  wallpaper: Wallpaper
  selectedId?: string
  collisionIds: ReadonlySet<string>
  /** 채광 보기. 해의 도면 방향과 고도 */
  sunlight?: PlanSun
}

export interface ViewerLabel {
  id: string
  left: number
  top: number
}

interface ViewerEvents {
  select: (id?: string) => void
  dragStart: () => void
  drag: (id: string, x: number, z: number) => void
  labels: (labels: ViewerLabel[]) => void
  /** 사용자가 시점을 돌리거나 당기는 동안 true */
  moving: (moving: boolean) => void
  /** true이면 카메라 조작만 허용하고 가구 선택과 이동을 막는다. */
  readOnly?: boolean
}

const INITIAL_DIRECTION = new Vector3(0.75, 0.95, 1.15).normalize()
const FLOOR = new Plane(new Vector3(0, 1, 0), 0)

const sameShape = (a: Furniture, b?: Furniture) =>
  !!b &&
  a.kind === b.kind &&
  a.status === b.status &&
  a.tone === b.tone &&
  a.width === b.width &&
  a.depth === b.depth &&
  a.height === b.height

/** 실시간 3D 편집 화면. 바뀐 때만 다시 그린다. */
export function createViewer(container: HTMLElement, events: ViewerEvents) {
  const renderer = new WebGLRenderer({ antialias: true, alpha: true })
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2))
  renderer.shadowMap.enabled = true
  renderer.shadowMap.type = PCFShadowMap
  // 해는 움직이지 않으므로 시점만 돌릴 때는 그림자가 그대로다. 배치나 숨긴 벽이 바뀔 때만 다시 그린다.
  renderer.shadowMap.autoUpdate = false
  const element = renderer.domElement
  element.style.cssText = 'display:block;width:100%;height:100%;touch-action:none'
  container.append(element)

  const camera = new PerspectiveCamera(30, 1, 0.1, 300)
  const controls = new OrbitControls(camera, element)
  controls.maxPolarAngle = Math.PI * 0.47
  controls.minDistance = 2
  controls.maxDistance = 80

  let state: ViewerState = {
    rooms: [],
    furniture: [],
    wallpaper: 'ivory',
    collisionIds: new Set(),
  }
  let plan: PlanScene | undefined
  let overlay = new Group()
  let frame = 0
  let fitted = false
  // 끌 때마다 표시를 새로 만들어도 재질은 그대로 쓴다. 재질을 버리면 셰이더를 다시 컴파일한다.
  const collisionMaterial = new MeshBasicMaterial({
    color: tokenColor('red600'),
    transparent: true,
    opacity: 0.32,
    depthWrite: false,
  })
  const selectionMaterial = new LineMaterial({ color: tokenColor('evergreen'), linewidth: 3 })

  const render = () => {
    frame = 0
    // 2D로 보는 동안에는 숨어 있으므로 그리지 않는다. 다시 보이면 크기가 바뀌어 바로 그린다.
    if (!plan || !element.width || !container.clientWidth) return
    if (plan.hideNearWalls(camera.position.clone().sub(controls.target).normalize())) {
      renderer.shadowMap.needsUpdate = true
    }
    renderer.render(plan.scene, camera)
    retired?.dispose()
    retired = undefined
    const { clientWidth, clientHeight } = container
    events.labels(
      state.furniture.map((item) => {
        const point = new Vector3(toWorld(item.x), toWorld(item.height) + 0.12, toWorld(item.z))
        point.project(camera)
        return {
          id: item.id,
          left: ((point.x + 1) / 2) * clientWidth,
          top: ((1 - point.y) / 2) * clientHeight,
        }
      }),
    )
  }
  const invalidate = () => {
    frame ||= requestAnimationFrame(render)
  }
  controls.addEventListener('change', invalidate)
  controls.addEventListener('start', () => events.moving(true))
  controls.addEventListener('end', () => events.moving(false))

  /** 선택은 외곽선, 충돌은 반투명 면으로 그려 동시에 구분되게 한다. */
  function drawOverlay() {
    if (!plan) return
    plan.scene.remove(overlay)
    overlay.traverse((part) => {
      if (part instanceof Mesh) part.geometry.dispose()
    })
    overlay = new Group()
    for (const item of state.furniture) {
      const isSelected = item.id === state.selectedId
      const isCollided = state.collisionIds.has(item.id)
      if (!isSelected && !isCollided) continue
      const size = [item.width, item.height, item.depth].map((mm) => toWorld(mm) + 0.03)
      const box = new BoxGeometry(...(size as [number, number, number]))
      const holder = new Group()
      if (isCollided) holder.add(new Mesh(box, collisionMaterial))
      if (isSelected) {
        const outline = new EdgesGeometry(box)
        const edges = new LineSegmentsGeometry().fromEdgesGeometry(outline)
        outline.dispose()
        holder.add(new LineSegments2(edges, selectionMaterial))
      }
      if (!isCollided) box.dispose()
      positionFurniture(holder, item)
      holder.position.y = toWorld(item.height) / 2 + 0.005
      overlay.add(holder)
    }
    plan.scene.add(overlay)
  }

  /**
   * 옛 장면은 새 장면을 한 번 그린 뒤에 버린다. 먼저 버리면 재질이 모두 사라져 셰이더를 다시 컴파일한다.
   * 그리기 전에 또 바뀌면 그사이 만든 장면은 그린 적이 없으므로 바로 버린다.
   */
  let retired: PlanScene | undefined
  function retire(old: PlanScene | undefined) {
    if (!old) return
    // 선택·충돌 표시는 다음 장면에서도 같은 재질을 쓰므로 함께 버리지 않는다.
    old.scene.remove(overlay)
    if (retired) old.dispose()
    else retired = old
  }

  function rebuild() {
    retire(plan)
    plan = undefined
    if (!state.rooms.length) {
      // 그릴 장면이 없으면 옛 장면을 기다릴 필요가 없다.
      retired?.dispose()
      retired = undefined
      return
    }
    plan = createPlanScene(state)
    plan.setSunlight(state.sunlight)
    const size = plan.bounds.getSize(new Vector3())
    const span = Math.ceil(Math.max(size.x, size.z) * 5)
    const grid = new GridHelper(span, span, tokenColor('gray300'), tokenColor('gray200'))
    const center = plan.bounds.getCenter(new Vector3())
    grid.position.set(center.x, -0.125, center.z)
    plan.scene.add(grid)
  }

  function update(next: ViewerState) {
    const previous = new Map(state.furniture.map((item) => [item.id, item]))
    // 다른 사람의 편집이 오면 바로 보이도록, 모양이 바뀐 때만 장면을 다시 만든다.
    const needsRebuild =
      next.rooms !== state.rooms ||
      next.furniture.length !== state.furniture.length ||
      next.furniture.some((item) => !sameShape(item, previous.get(item.id)))
    const repaint = next.wallpaper !== state.wallpaper
    const relight =
      next.sunlight?.azimuth !== state.sunlight?.azimuth ||
      next.sunlight?.altitude !== state.sunlight?.altitude
    if (relight) renderer.shadowMap.needsUpdate = true
    // 선택만 바뀌면 가구 목록은 그대로다. 가구가 움직였을 때만 그림자를 다시 그린다.
    if (needsRebuild || next.furniture !== state.furniture) renderer.shadowMap.needsUpdate = true
    state = next
    if (needsRebuild) rebuild()
    else if (repaint) plan?.setWallpaper(state.wallpaper)
    if (!needsRebuild && relight) plan?.setSunlight(state.sunlight)
    for (const item of state.furniture) {
      const model = plan?.furniture.get(item.id)
      if (model) positionFurniture(model, item)
    }
    drawOverlay()
    if (!fitted) fit()
    invalidate()
  }

  function fit(room?: Room) {
    if (!plan || !container.clientWidth) return
    const bounds: Box3 = plan.bounds.clone()
    if (room) {
      bounds.min.set(toWorld(room.x), 0, toWorld(room.z))
      bounds.max.set(
        toWorld(room.x + room.width),
        toWorld(room.height),
        toWorld(room.z + room.depth),
      )
    }
    const direction = fitted
      ? camera.position.clone().sub(controls.target).normalize()
      : INITIAL_DIRECTION
    const center = bounds.getCenter(new Vector3())
    // 왼쪽 위 도구와 겹치지 않도록 방의 절반 높이를 중심으로 본다.
    camera.position.copy(center).add(direction)
    camera.lookAt(center)
    camera.updateMatrixWorld()
    const tan = Math.tan((camera.fov * Math.PI) / 360)
    let distance = 0
    for (const x of [bounds.min.x, bounds.max.x])
      for (const y of [bounds.min.y, bounds.max.y])
        for (const z of [bounds.min.z, bounds.max.z]) {
          const point = camera.worldToLocal(new Vector3(x, y, z))
          const reach = Math.max(Math.abs(point.y), Math.abs(point.x) / camera.aspect) / tan
          distance = Math.max(distance, reach + point.z + 1)
        }
    controls.target.copy(center)
    camera.position.copy(center).addScaledVector(direction, distance * 1.15)
    controls.update()
    fitted = true
    invalidate()
  }

  function zoom(factor: number) {
    const offset = camera.position.clone().sub(controls.target)
    offset.setLength(
      Math.min(controls.maxDistance, Math.max(controls.minDistance, offset.length() / factor)),
    )
    camera.position.copy(controls.target).add(offset)
    controls.update()
    invalidate()
  }

  const raycaster = new Raycaster()
  const aim = (event: PointerEvent) => {
    const rect = element.getBoundingClientRect()
    raycaster.setFromCamera(
      new Vector2(
        ((event.clientX - rect.left) / rect.width) * 2 - 1,
        1 - ((event.clientY - rect.top) / rect.height) * 2,
      ),
      camera,
    )
  }
  const floorPoint = () => raycaster.ray.intersectPlane(FLOOR, new Vector3())

  let drag: { id: string; offsetX: number; offsetZ: number; moved: boolean } | undefined
  let pressed: { x: number; y: number } | undefined

  /** 문·창을 여닫는 동안만 매 프레임 그린다. */
  let swinging = 0
  let lastSwing = 0
  const swing = (now: number) => {
    const dt = Math.min((now - lastSwing) / 1000, 0.05)
    lastSwing = now
    const more = plan?.animateOpenings(dt) ?? false
    invalidate()
    swinging = more ? requestAnimationFrame(swing) : 0
  }

  const onPointerDown = (event: PointerEvent) => {
    if (event.button !== 0 || !plan) return
    pressed = { x: event.clientX, y: event.clientY }
    aim(event)
    const hit = events.readOnly
      ? undefined
      : raycaster.intersectObjects([...plan.furniture.values()], true)[0]
    // 문·창이 가구보다 앞에 있으면 누른 문·창을 여닫는다. 보기 전용 화면에서도 된다.
    const opening = plan.pickOpening(raycaster)
    if (opening && (!hit || opening.distance < hit.distance)) {
      event.stopImmediatePropagation()
      pressed = undefined
      opening.toggle()
      if (!swinging) {
        lastSwing = performance.now()
        swinging = requestAnimationFrame(swing)
      }
      return
    }
    if (events.readOnly) return
    const id = furnitureIdOf(hit?.object)
    const item = state.furniture.find((entry) => entry.id === id)
    const point = floorPoint()
    if (!item || !point) return
    // 가구를 잡으면 시점 회전 대신 가구를 옮긴다.
    event.stopImmediatePropagation()
    element.setPointerCapture(event.pointerId)
    drag = {
      id: item.id,
      offsetX: item.x - point.x * 1000,
      offsetZ: item.z - point.z * 1000,
      moved: false,
    }
    events.select(item.id)
  }
  const isClick = (event: PointerEvent) =>
    !!pressed && Math.hypot(event.clientX - pressed.x, event.clientY - pressed.y) < 4
  const onPointerMove = (event: PointerEvent) => {
    if (!drag) {
      // 누를 수 있는 문·창 위에서는 손가락 모양으로 알려 준다.
      if (!plan || event.buttons) return
      aim(event)
      element.style.cursor = plan.pickOpening(raycaster) ? 'pointer' : ''
      return
    }
    if (!drag.moved) {
      if (isClick(event)) return
      drag.moved = true
      events.dragStart()
    }
    aim(event)
    const point = floorPoint()
    if (point) events.drag(drag.id, point.x * 1000 + drag.offsetX, point.z * 1000 + drag.offsetZ)
  }
  const onPointerUp = (event: PointerEvent) => {
    if (!drag && isClick(event)) events.select(undefined)
    drag = undefined
    pressed = undefined
  }
  element.addEventListener('pointerdown', onPointerDown, { capture: true })
  element.addEventListener('pointermove', onPointerMove)
  element.addEventListener('pointerup', onPointerUp)
  element.addEventListener('pointercancel', () => (drag = pressed = undefined))

  const observer = new ResizeObserver(() => {
    const { clientWidth, clientHeight } = container
    if (!clientWidth || !clientHeight) return
    renderer.setSize(clientWidth, clientHeight, false)
    camera.aspect = clientWidth / clientHeight
    camera.updateProjectionMatrix()
    if (!fitted) fit()
    // 크기를 바꾸면 캔버스가 지워지므로 바로 다시 그린다.
    cancelAnimationFrame(frame)
    render()
  })
  observer.observe(container)

  return {
    update,
    fit,
    zoom,
    dispose() {
      cancelAnimationFrame(frame)
      cancelAnimationFrame(swinging)
      observer.disconnect()
      controls.dispose()
      retired?.dispose()
      plan?.dispose()
      overlay.traverse((part) => {
        if (part instanceof Mesh) part.geometry.dispose()
      })
      collisionMaterial.dispose()
      selectionMaterial.dispose()
      renderer.dispose()
      element.remove()
    },
  }
}

export type Viewer = ReturnType<typeof createViewer>
