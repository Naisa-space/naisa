import { describe, expect, it } from 'vitest'

import { keepInPlace, type PlanView } from './keepInPlace'

/** 화면 좌표 = 캔버스 중심 + (평면 좌표 - 보기 중심) / 축척 */
const toScreen = (
  view: PlanView,
  center: { x: number; y: number },
  point: { x: number; z: number },
) => ({
  x: center.x + (point.x - view.x) / view.scale,
  y: center.y + (point.z - view.z) / view.scale,
})

describe('keepInPlace', () => {
  it('패널을 접어 캔버스가 넓어져도 평면도의 화면 위치가 그대로다', () => {
    const view = { x: 3000, z: 2000, scale: 10 }
    const point = { x: 4200, z: 1500 }
    const before = { x: 600, y: 400 }
    const after = { x: 780, y: 400 } // 오른쪽 패널 360px가 사라져 중심이 180px 옮겨 갔다.
    const seen = toScreen(view, before, point)

    keepInPlace(view, before, after)

    expect(toScreen(view, after, point)).toEqual(seen)
  })

  it('위쪽 줄이 생겨 캔버스가 낮아져도 평면도가 위아래로 움직이지 않는다', () => {
    const view = { x: 0, z: 0, scale: 25 }
    const point = { x: -1000, z: 2500 }
    const before = { x: 500, y: 300 }
    const after = { x: 500, y: 324 } // 48px 줄이 위에 생겨 중심이 24px 내려갔다.
    const seen = toScreen(view, before, point)

    keepInPlace(view, before, after)

    expect(toScreen(view, after, point)).toEqual(seen)
    expect(view.scale).toBe(25)
  })
})
