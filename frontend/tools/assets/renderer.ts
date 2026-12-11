import {
  AmbientLight,
  Box3,
  DirectionalLight,
  type Group,
  Mesh,
  OrthographicCamera,
  PCFShadowMap,
  PlaneGeometry,
  Scene,
  ShadowMaterial,
  Vector3,
  WebGLRenderer,
} from 'three'

import '@naisa/ui/styles.css'
import { FURNITURE_CATALOG } from '@/entities/workspace'

import {
  archiveBox,
  character,
  door,
  furniture,
  house,
  miniatureRoom,
  person,
  windowFrame,
} from './models'

interface Asset {
  build: () => Group
  width: number
  height: number
  view?: [number, number, number]
  /** 바닥이 있는 장면은 접지 그림자를 더 옅게 */
  shadow?: number
}

const pose = (name: Parameters<typeof character>[0]): Asset => ({
  build: () => character(name),
  width: 480,
  height: 480,
})

/** 가구와 문·창은 시점과 조명이 같다. */
const thumbnail = (build: Asset['build']): Asset => ({
  build,
  width: 192,
  height: 192,
  view: [0.8, 0.75, 1],
  shadow: 0.2,
})

const assets: Record<string, Asset> = {
  'nav-home': { build: house, width: 192, height: 192 },
  'nav-workspaces': { build: archiveBox, width: 192, height: 192 },
  'nav-mypage': { build: person, width: 192, height: 192, view: [0.25, 0.3, 1] },
  'hero-room': {
    build: miniatureRoom,
    width: 1280,
    height: 1040,
    view: [0.9, 0.78, 1],
    shadow: 0.25,
  },
  'character-wave': pose('wave'),
  'character-plan': pose('plan'),
  'character-measure': pose('measure'),
  'character-clipboard': pose('clipboard'),
  ...Object.fromEntries(
    FURNITURE_CATALOG.map(({ kind }) => [`furniture/${kind}`, thumbnail(() => furniture(kind))]),
  ),
  'opening/door': thumbnail(door),
  'opening/window': thumbnail(windowFrame),
}

const SAMPLES = 128

/** 방향을 조금씩 바꾼 조명 결과를 평균 내서 넓고 부드러운 그림자를 만든다. */
function render({ build, width, height, view = [0.45, 0.5, 1], shadow = 0.32 }: Asset): string {
  const scale = width < 400 ? 4 : 2
  const w = width * scale
  const h = height * scale
  const renderer = new WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true })
  renderer.setSize(w, h)
  renderer.shadowMap.enabled = true
  renderer.shadowMap.type = PCFShadowMap

  const scene = new Scene()
  const model = build()
  scene.add(model)
  const bounds = new Box3().setFromObject(model)
  const center = bounds.getCenter(new Vector3())
  const radius = bounds.getSize(new Vector3()).length() / 2

  const ground = new Mesh(new PlaneGeometry(50, 50), new ShadowMaterial({ opacity: shadow }))
  ground.rotation.x = -Math.PI / 2
  ground.position.y = bounds.min.y
  ground.receiveShadow = true
  const light = new DirectionalLight('#fffaf2', 3.3)
  light.castShadow = true
  light.shadow.mapSize.set(2048, 2048)
  light.shadow.normalBias = radius * 0.008
  const range = radius * 1.15
  Object.assign(light.shadow.camera, {
    left: -range,
    right: range,
    top: range,
    bottom: -range,
    far: radius * 8,
  })
  light.target.position.copy(center)
  scene.add(ground, light, light.target, new AmbientLight('#fffdf8', 1.55))

  const camera = new OrthographicCamera(-1, 1, 1, -1, 0.01, 100)
  camera.position.copy(center).addScaledVector(new Vector3(...view).normalize(), 30)
  camera.lookAt(center)
  camera.updateMatrixWorld()
  const projected = new Box3()
  const vertex = new Vector3()
  model.traverse((object) => {
    if (!(object instanceof Mesh)) return
    const position = object.geometry.getAttribute('position')
    for (let i = 0; i < position.count; i++)
      projected.expandByPoint(
        camera.worldToLocal(object.localToWorld(vertex.fromBufferAttribute(position, i))),
      )
  })
  const size = projected.getSize(new Vector3())
  const middle = projected.getCenter(new Vector3())
  const half = (Math.max(size.y, size.x / (w / h)) / 2) * 1.1
  Object.assign(camera, {
    left: middle.x - half * (w / h),
    right: middle.x + half * (w / h),
    top: middle.y + half,
    bottom: middle.y - half,
  })
  camera.updateProjectionMatrix()

  const gl = renderer.getContext()
  const pixels = new Uint8Array(w * h * 4)
  const total = new Float32Array(w * h * 4)
  for (let i = 0; i < SAMPLES; i++) {
    const a = ((i + 0.5) / SAMPLES) * 0.94
    const angle = i * Math.PI * (3 - Math.sqrt(5))
    const dome = new Vector3(
      Math.cos(angle) * Math.sqrt(a),
      Math.sqrt(1 - a),
      Math.sin(angle) * Math.sqrt(a),
    )
    // 절반은 좌측 상단의 큰 조명, 절반은 하늘 전체
    const direction =
      i % 2 ? dome : new Vector3(-0.55, 1, 0.75).normalize().addScaledVector(dome, 0.35).normalize()
    light.position.copy(center).addScaledVector(direction, radius * 4)
    renderer.render(scene, camera)
    gl.readPixels(0, 0, w, h, gl.RGBA, gl.UNSIGNED_BYTE, pixels)
    for (let p = 0; p < pixels.length; p++) total[p]! += pixels[p]!
  }

  const canvas = document.createElement('canvas')
  canvas.width = w
  canvas.height = h
  const context = canvas.getContext('2d')!
  const image = context.createImageData(w, h)
  for (let y = 0; y < h; y++)
    for (let x = 0; x < w; x++) {
      const from = ((h - 1 - y) * w + x) * 4
      const to = (y * w + x) * 4
      const alpha = total[from + 3]! / SAMPLES
      for (let c = 0; c < 3; c++)
        image.data[to + c] = alpha ? (total[from + c]! / SAMPLES / alpha) * 255 : 0
      // 그림자만 있는 부분은 가장자리로 갈수록 지워 네모난 경계가 보이지 않게 한다.
      const edge = Math.min(x / w, 1 - x / w, y / h, 1 - y / h) / 0.14
      image.data[to + 3] = alpha < 100 ? alpha * Math.min(1, edge) ** 1.5 : alpha
    }
  context.putImageData(image, 0, 0)

  const output = document.createElement('canvas')
  output.width = width
  output.height = height
  const outputContext = output.getContext('2d')!
  outputContext.imageSmoothingQuality = 'high'
  outputContext.drawImage(canvas, 0, 0, width, height)
  renderer.dispose()
  renderer.forceContextLoss()
  return output.toDataURL('image/webp', 0.9)
}

declare global {
  interface Window {
    assetNames: string[]
    renderAsset: (name: string) => string
  }
}
window.renderAsset = (name) => render(assets[name]!)
window.assetNames = Object.keys(assets)
