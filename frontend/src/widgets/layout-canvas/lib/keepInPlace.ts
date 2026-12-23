/** 화면 좌표(px) */
export interface ScreenPoint {
  x: number
  y: number
}

/** 2D 평면도의 보기 상태. 화면 중심이 가리키는 mm 좌표와 1px이 나타내는 mm */
export interface PlanView {
  x: number
  z: number
  scale: number
}

/**
 * 캔버스 크기가 바뀌어 중심의 화면 좌표가 `before`에서 `after`로 옮겨 갈 때, 평면도가 화면에서 제자리에
 * 있도록 보기 중심을 옮긴다. 그리는 기준이 캔버스 중심이라 그대로 두면 바뀐 크기의 절반만큼 미끄러진다(#197).
 */
export function keepInPlace(view: PlanView, before: ScreenPoint, after: ScreenPoint) {
  view.x += (after.x - before.x) * view.scale
  view.z += (after.y - before.y) * view.scale
}
