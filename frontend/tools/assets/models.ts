import {
  CapsuleGeometry,
  ConeGeometry,
  CylinderGeometry,
  ExtrudeGeometry,
  Group,
  type BufferGeometry,
  Mesh,
  MeshStandardMaterial,
  Shape,
  SphereGeometry,
  TorusGeometry,
} from 'three'
import { RoundedBoxGeometry } from 'three/addons/geometries/RoundedBoxGeometry.js'

import { FURNITURE_CATALOG, type FurnitureKind } from '@/entities/workspace'
import { createFurnitureModel, tokenColor } from '@/entities/workspace/scene'

type Triple = [number, number, number]

const COLOR = {
  yellow: '#f2c45c',
  yellowDark: '#e3ae43',
  coral: '#f0a17c',
  face: '#4a2c25',
  cream: '#f4ecdc',
  wall: '#f3f1eb',
  wood: '#c9a77c',
  kraft: '#d5b183',
  paper: '#fbfaf5',
}

function mesh(geometry: BufferGeometry, color: string, position: Triple = [0, 0, 0]) {
  const result = new Mesh(geometry, new MeshStandardMaterial({ color, roughness: 0.95 }))
  result.position.set(...position)
  result.castShadow = result.receiveShadow = true
  return result
}
const box = ([w, h, d]: Triple, color: string, position: Triple, radius = 0.04) =>
  mesh(
    new RoundedBoxGeometry(w, h, d, 8, Math.min(radius, w / 2.01, h / 2.01, d / 2.01)),
    color,
    position,
  )
function ball(scale: Triple, color: string, position: Triple) {
  const result = mesh(new SphereGeometry(1, 40, 28), color, position)
  result.scale.set(...scale)
  return result
}
const tube = (radius: number, height: number, color: string, position: Triple) =>
  mesh(new CylinderGeometry(radius, radius, height, 48), color, position)

export type Pose = 'wave' | 'plan' | 'measure' | 'clipboard' | 'box'

/** 남이사: 테이프를 붙인 둥근 이삿짐 상자. 얼굴 비율은 그대로 두고 자세와 소품만 바꾼다. */
export function character(pose: Pose, color = COLOR.yellow): Group {
  const group = new Group()
  const tape = tokenColor('fairgreen')
  const front = 0.41
  group.add(
    box([1.06, 0.86, 0.8], color, [0, 0.55, 0], 0.15),
    box([1.09, 0.28, 0.83], color, [0, 1.02, 0], 0.11),
    box([0.25, 0.025, 0.8], tape, [0, 1.163, 0], 0.012),
    box([0.25, 0.3, 0.03], tape, [0, 1.03, front + 0.005], 0.012),
  )
  for (const side of [-1, 1]) {
    group.add(
      ball([0.17, 0.1, 0.2], color, [side * 0.27, 0.1, 0.36]),
      ball([0.055, 0.07, 0.03], COLOR.face, [side * 0.25, 0.68, front - 0.005]),
      ball([0.075, 0.042, 0.012], COLOR.coral, [side * 0.38, 0.55, front - 0.012]),
    )
  }
  const smile = mesh(new TorusGeometry(0.085, 0.017, 16, 32, Math.PI * 0.8), COLOR.face, [
    0,
    0.62,
    front,
  ])
  smile.rotation.z = Math.PI * 1.1
  group.add(smile)

  const arm = (side: number, forward = 0) => {
    const limb = mesh(new CapsuleGeometry(0.085, 0.2, 12, 24), color, [side * 0.6, 0.56, forward])
    limb.rotation.set(forward ? -1.1 : 0, 0, side * 0.45)
    group.add(limb)
  }
  const evergreen = tokenColor('evergreen')

  if (pose === 'wave') {
    arm(-1)
    const raised = mesh(new CapsuleGeometry(0.09, 0.36, 12, 24), color, [0.7, 0.9, 0.16])
    raised.rotation.z = -0.55
    group.add(raised)
  } else if (pose === 'plan') {
    arm(-1)
    arm(1, 0.22)
    const roll = new Group()
    roll.add(
      tube(0.1, 1.15, COLOR.paper, [0, 0, 0]),
      tube(0.103, 0.1, evergreen, [0, -0.05, 0]),
      tube(0.06, 1.153, tokenColor('gray300'), [0, 0, 0]),
    )
    roll.position.set(0.68, 0.68, 0.42)
    roll.rotation.z = -0.2
    group.add(roll)
  } else if (pose === 'measure') {
    arm(-1, 0.22)
    arm(1, 0.22)
    const reel = mesh(new CylinderGeometry(0.17, 0.17, 0.13, 48), evergreen, [-0.6, 0.42, 0.5])
    reel.rotation.x = Math.PI / 2
    const hub = mesh(new CylinderGeometry(0.07, 0.07, 0.14, 32), COLOR.cream, [-0.6, 0.42, 0.5])
    hub.rotation.x = Math.PI / 2
    group.add(reel, hub, box([1.2, 0.075, 0.015], COLOR.cream, [0.02, 0.3, 0.52], 0.005))
    for (let i = 0; i < 11; i++)
      group.add(
        box([0.012, i % 5 ? 0.028 : 0.05, 0.004], COLOR.face, [-0.4 + i * 0.1, 0.31, 0.53], 0.001),
      )
  } else if (pose === 'clipboard') {
    arm(-1)
    arm(1, 0.22)
    const board = new Group()
    board.add(
      box([0.5, 0.66, 0.035], evergreen, [0, 0, 0], 0.016),
      box([0.42, 0.54, 0.02], COLOR.paper, [0, -0.03, 0.02], 0.008),
      box([0.18, 0.07, 0.05], COLOR.wood, [0, 0.31, 0.02], 0.02),
    )
    for (let i = 0; i < 3; i++)
      board.add(
        box([0.055, 0.055, 0.012], tape, [-0.13, 0.12 - i * 0.14, 0.034], 0.005),
        box([0.2, 0.025, 0.012], tokenColor('gray300'), [0.05, 0.12 - i * 0.14, 0.034], 0.005),
      )
    board.position.set(0.66, 0.56, 0.5)
    board.rotation.set(-0.18, -0.15, -0.08)
    group.add(board)
  } else {
    arm(-1, 0.22)
    arm(1, 0.22)
    group.add(
      box([0.66, 0.4, 0.4], COLOR.kraft, [0, 0.3, 0.66], 0.04),
      box([0.12, 0.01, 0.39], evergreen, [0, 0.503, 0.66], 0.004),
    )
  }
  return group
}

export function house(): Group {
  const group = new Group()
  const evergreen = tokenColor('evergreen')
  const gable = new Shape()
  gable.moveTo(-0.6, 0)
  gable.lineTo(0.6, 0)
  gable.lineTo(0, 0.55)
  const attic = mesh(
    new ExtrudeGeometry(gable, { depth: 0.9, bevelEnabled: false }),
    COLOR.cream,
    [0, 0.8, -0.45],
  )
  group.add(box([1.2, 0.82, 0.96], COLOR.cream, [0, 0.41, 0], 0.05), attic)
  for (const side of [-1, 1]) {
    const roof = box([1.04, 0.15, 1.24], evergreen, [side * 0.37, 1.12, 0], 0.065)
    roof.rotation.z = -side * 0.742
    group.add(roof)
  }
  group.add(
    box([0.2, 0.44, 0.2], COLOR.wood, [0.42, 1.38, -0.2], 0.04),
    box([0.34, 0.56, 0.07], tokenColor('darkivy'), [-0.2, 0.28, 0.48], 0.03),
    ball([0.028, 0.028, 0.028], COLOR.yellow, [-0.1, 0.28, 0.53]),
    box([0.34, 0.34, 0.06], COLOR.wood, [0.3, 0.46, 0.47], 0.03),
    box([0.25, 0.25, 0.04], COLOR.yellow, [0.3, 0.46, 0.49], 0.02),
    ball([0.2, 0.2, 0.18], tokenColor('fairgreen'), [0.62, 0.17, 0.5]),
  )
  return group
}

/** work-spaces: 도면이 꽂힌 이삿짐 상자 */
export function archiveBox(): Group {
  const group = new Group()
  const evergreen = tokenColor('evergreen')
  const side = COLOR.kraft
  group.add(
    box([1.3, 0.06, 0.9], side, [0, 0.03, 0], 0.02),
    box([1.3, 0.76, 0.08], side, [0, 0.4, 0.42], 0.03),
    box([1.3, 0.76, 0.08], side, [0, 0.4, -0.42], 0.03),
    box([0.08, 0.76, 0.9], side, [-0.62, 0.4, 0], 0.03),
    box([0.08, 0.76, 0.9], side, [0.62, 0.4, 0], 0.03),
    box([0.5, 0.26, 0.03], COLOR.paper, [0, 0.42, 0.465], 0.012),
    box([0.3, 0.05, 0.02], evergreen, [0, 0.42, 0.485], 0.008),
  )
  const flap = box([0.42, 0.05, 0.88], side, [0.8, 0.66, 0], 0.02)
  flap.rotation.z = -0.75
  const flapLeft = box([0.42, 0.05, 0.88], side, [-0.8, 0.66, 0], 0.02)
  flapLeft.rotation.z = 0.75
  group.add(flap, flapLeft)
  const rolls: [number, number, number, string][] = [
    [-0.34, 0.0, 0.16, evergreen],
    [-0.02, -0.14, -0.04, tokenColor('beechnut')],
    [0.32, 0.04, -0.18, tokenColor('darkivy')],
  ]
  for (const [x, z, tilt, band] of rolls) {
    const roll = new Group()
    roll.add(
      tube(0.13, 1.1, COLOR.paper, [0, 0, 0]),
      tube(0.134, 0.13, band, [0, 0.24, 0]),
      tube(0.075, 1.104, tokenColor('gray300'), [0, 0, 0]),
    )
    roll.position.set(x, 0.72, z)
    roll.rotation.z = tilt
    group.add(roll)
  }
  return group
}

export function person(): Group {
  const group = new Group()
  const body = mesh(new CapsuleGeometry(0.46, 0.22, 24, 48), tokenColor('evergreen'), [0, 0.42, 0])
  body.scale.set(1.12, 1, 0.82)
  const hair = ball([0.39, 0.37, 0.38], COLOR.face, [0, 1.25, -0.05])
  group.add(
    body,
    ball([0.355, 0.36, 0.34], '#f3cfad', [0, 1.17, 0.04]),
    hair,
    ball([0.13, 0.06, 0.06], COLOR.cream, [0, 0.82, 0.3]),
  )
  for (const side of [-1, 1])
    group.add(ball([0.035, 0.045, 0.02], COLOR.face, [side * 0.12, 1.13, 0.37]))
  const smile = mesh(
    new TorusGeometry(0.06, 0.013, 12, 24, Math.PI * 0.8),
    COLOR.face,
    [0, 1.07, 0.375],
  )
  smile.rotation.z = Math.PI * 1.1
  group.add(smile)
  return group
}

export function furniture(kind: FurnitureKind): Group {
  const item = FURNITURE_CATALOG.find((entry) => entry.kind === kind)!
  return createFurnitureModel(kind, item, tokenColor('darkivy'))
}

/** 벽에 낸 창. 방 구조이므로 배치하는 가구와 따로 둔다. */
export function windowFrame(): Group {
  const group = new Group()
  group.add(
    box([1.7, 1.3, 0.1], COLOR.wood, [0, 0.72, 0], 0.03),
    box([1.84, 0.07, 0.26], COLOR.wood, [0, 0.035, 0.06], 0.025),
  )
  for (const side of [-1, 1])
    group.add(
      box([0.75, 1.14, 0.06], COLOR.cream, [side * 0.39, 0.72, 0.04], 0.02),
      box([0.63, 1.02, 0.04], tokenColor('wall-sky'), [side * 0.39, 0.72, 0.06], 0.01),
      box([0.63, 0.035, 0.03], COLOR.cream, [side * 0.39, 0.72, 0.075], 0.01),
    )
  group.add(box([0.03, 0.14, 0.03], tokenColor('evergreen'), [0.06, 0.72, 0.085], 0.01))
  return group
}

export function door(): Group {
  const group = new Group()
  const evergreen = tokenColor('evergreen')
  group.add(
    box([0.08, 2.1, 0.16], COLOR.wood, [-0.46, 1.05, 0], 0.02),
    box([0.08, 2.1, 0.16], COLOR.wood, [0.46, 1.05, 0], 0.02),
    box([1, 0.08, 0.16], COLOR.wood, [0, 2.1, 0], 0.02),
    box([0.84, 2.05, 0.06], evergreen, [0, 1.03, 0], 0.015),
    box([0.58, 0.8, 0.03], tokenColor('darkivy'), [0, 1.5, 0.025], 0.012),
    box([0.58, 0.72, 0.03], tokenColor('darkivy'), [0, 0.55, 0.025], 0.012),
    ball([0.04, 0.04, 0.04], COLOR.yellow, [0.35, 1, 0.07]),
  )
  return group
}

/** 인트로 대표 이미지: 앞이 열린 미니어처 거실 */
export function miniatureRoom(): Group {
  const group = new Group()
  const put = (object: Group, x: number, z: number, turn = 0, y = 0, scale = 1) => {
    object.position.set(x, y, z)
    object.rotation.y = turn
    object.scale.multiplyScalar(scale)
    group.add(object)
  }
  const greenlily = tokenColor('greenlily')
  group.add(
    box([4.3, 0.2, 3.8], COLOR.wood, [0, -0.1, 0], 0.07),
    box([4.3, 2.5, 0.16], COLOR.wall, [0, 1.2, -1.85], 0.05),
    box([0.16, 2.5, 3.8], COLOR.wall, [-2.1, 1.2, 0], 0.05),
    box([4.1, 0.75, 0.05], greenlily, [0.05, 0.38, -1.76], 0.02),
    box([0.05, 0.75, 3.6], greenlily, [-2.0, 0.38, 0.05], 0.02),
    box([1.7, 1.2, 0.1], COLOR.wood, [0.35, 1.55, -1.75], 0.03),
    box([0.74, 1.04, 0.06], '#fdf6df', [-0.04, 1.55, -1.71], 0.02),
    box([0.74, 1.04, 0.06], '#fdf6df', [0.74, 1.55, -1.71], 0.02),
    box([0.06, 0.62, 0.8], COLOR.wood, [-2.0, 1.6, 0.35], 0.02),
    box([0.05, 0.5, 0.68], tokenColor('aloewash'), [-1.98, 1.6, 0.35], 0.02),
  )
  for (let i = 0; i < 4; i++)
    for (const x of [-0.66, 1.36])
      group.add(tube(0.06, 1.5, tokenColor('oilgreen'), [x + (i - 1.5) * 0.085, 1.45, -1.68]))
  put(furniture('sofa'), 0.35, -1.18)
  put(
    createFurnitureModel('rug', { width: 2300, depth: 1500, height: 20 }, tokenColor('aloewash')),
    0.35,
    0.15,
  )
  put(
    createFurnitureModel('table', { width: 1000, depth: 600, height: 400 }, COLOR.cream),
    0.4,
    0.1,
  )
  put(furniture('plant'), -1.65, -1.4)
  put(
    createFurnitureModel('lamp', { width: 420, depth: 420, height: 1600 }, COLOR.cream),
    1.78,
    -1.4,
  )
  put(
    createFurnitureModel('box', { width: 620, depth: 460, height: 420 }, tokenColor('evergreen')),
    -1.6,
    0.35,
    Math.PI / 2,
  )
  put(
    createFurnitureModel('box', { width: 460, depth: 360, height: 300 }, tokenColor('fairgreen')),
    -1.6,
    0.35,
    Math.PI / 2 + 0.25,
    0.42,
  )
  put(character('box'), -0.95, 1.15, 0.6, 0, 0.72)
  const pot = new Group()
  pot.add(mesh(new CylinderGeometry(0.06, 0.045, 0.1, 24), COLOR.cream, [0, 0.05, 0]))
  for (let i = 0; i < 5; i++) {
    const leaf = mesh(new ConeGeometry(0.025, 0.16, 12), tokenColor('fairgreen'), [
      Math.cos(i * 1.26) * 0.03,
      0.16,
      Math.sin(i * 1.26) * 0.03,
    ])
    leaf.rotation.set(Math.sin(i * 1.26) * 0.4, 0, -Math.cos(i * 1.26) * 0.4)
    pot.add(leaf)
  }
  put(pot, 0.65, 0.1, 0, 0.4)
  return group
}
