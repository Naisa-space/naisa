import {
  type Opening,
  type Room,
  roomTypeOf,
  sharedEdge,
  WALL_THICKNESS,
  type WallSide,
} from '@/entities/workspace'

import type { ScannedLayout, ScannedRoom } from '../api/floorPlanScanApi'
import {
  DEFAULT_HEIGHT,
  type Line,
  lineLength,
  OPENING_MIN,
  ROOM_RANGE,
  round,
  wallLength,
} from './structure'

/** AI 좌표의 한 변 길이. 이미지 가로·세로를 각각 0~1000으로 본다. */
const GRID = 1000
/**
 * 이 간격(0~1000 기준) 안의 벽 선은 같은 벽으로 맞춘다. AI는 맞닿은 두 방의 경계를 조금씩 다르게 읽는데,
 * 그대로 두면 방이 겹치거나 틈이 생겨 "확인 필요"가 뜬다. 1024px 도면에서 약 12px이다.
 */
const ALIGN = 12

/**
 * 문 없이 트여 있는 경우가 많은 공용 공간. AI는 도면에 벽선이 없어도 이름이 다르면 다른 방으로 나누곤 해서,
 * 맞닿은 두 공용 공간 사이에 문이 없으면 벽 없이 잇는다(#199). 현관은 단 차이·중문이 있어 넣지 않는다.
 */
const COMMON_SPACE = /거실|주방|부엌|식당|다이닝|복도|홀|LDK|living|kitchen|dining|hall/i
/** 이보다 넓은 한 짝 여닫이는 거의 없다. AI가 여닫이로 읽어도 미닫이(대개 유리 미닫이)로 본다(#199). */
const SWING_MAX = 1300

interface Size {
  width: number
  height: number
}

/** AI가 고른 기준선을 이미지 px 선과 실제 길이(mm)로 바꾼다. 기준 길이 단계에서 그대로 보여 고칠 수 있다. */
export function scaleLineOf(layout: ScannedLayout, image: Size): { line: Line; length: number } {
  const { x1, y1, x2, y2, mm } = layout.scale
  return {
    line: {
      from: { x: (x1 / GRID) * image.width, z: (y1 / GRID) * image.height },
      to: { x: (x2 / GRID) * image.width, z: (y2 / GRID) * image.height },
    },
    length: mm,
  }
}

/** 기준선에서 구한 1px당 mm. 선이 너무 짧으면 undefined */
export function scaleOf(layout: ScannedLayout, image: Size): number | undefined {
  const { line, length } = scaleLineOf(layout, image)
  const pixels = lineLength(line)
  return pixels >= 1 ? length / pixels : undefined
}

/** 가까운 값끼리 묶어 평균으로 바꾸는 표 */
function alignmentOf(values: number[]): Map<number, number> {
  const sorted = [...new Set(values)].sort((a, b) => a - b)
  const result = new Map<number, number>()
  let group: number[] = []
  const flush = () => {
    const mean = group.reduce((sum, value) => sum + value, 0) / group.length
    for (const value of group) result.set(value, mean)
    group = []
  }
  for (const value of sorted) {
    if (group.length && value - group[0]! > ALIGN) flush()
    group.push(value)
  }
  if (group.length) flush()
  return result
}

/** 이름이 겹치면 번호를 붙인다(방 → 방 1, 방 2). */
function uniqueNames(rooms: readonly ScannedRoom[]): string[] {
  const total = new Map<string, number>()
  for (const { name } of rooms) total.set(name, (total.get(name) ?? 0) + 1)
  const seen = new Map<string, number>()
  return rooms.map(({ name }) => {
    if (total.get(name) === 1) return name
    const index = (seen.get(name) ?? 0) + 1
    seen.set(name, index)
    return `${name} ${index}`
  })
}

/** 벽 위 구간(mm)을 벽 길이 안으로 넣고 최소 폭을 맞춘다. 벽이 너무 짧으면 undefined */
function fitOpening(from: number, to: number, length: number): [number, number] | undefined {
  if (length < OPENING_MIN) return undefined
  let start = Math.max(0, Math.min(from, to))
  let end = Math.min(length, Math.max(from, to))
  if (end - start < OPENING_MIN) {
    const center = Math.min(Math.max((start + end) / 2, OPENING_MIN / 2), length - OPENING_MIN / 2)
    start = center - OPENING_MIN / 2
    end = center + OPENING_MIN / 2
  }
  const offset = Math.max(0, round(start))
  const width = Math.min(round(end - start), length - offset)
  return width >= OPENING_MIN ? [offset, width] : undefined
}

/** 같은 벽에서 앞의 것과 겹치는 문·창은 버린다. */
function withoutOverlaps(openings: Opening[]): Opening[] {
  const kept: Opening[] = []
  for (const opening of [...openings].sort((a, b) => a.offset - b.offset)) {
    const clash = kept.some(
      (other) =>
        other.wall === opening.wall &&
        opening.offset < other.offset + other.width &&
        other.offset < opening.offset + opening.width,
    )
    if (!clash) kept.push(opening)
  }
  return kept
}

/**
 * AI 결과를 편집기의 방으로 바꾼다.
 * 1. 거의 같은 벽 선을 하나로 맞춘다.
 * 2. 벽 중심선 사각형을 벽 두께의 절반씩 안으로 줄여 방 안쪽으로 만든다. 맞닿은 방은 정확히 벽 하나만큼 떨어진다.
 * 3. 문·창은 벽 위 위치로 바꾸고, 최소 폭을 맞추고, 겹치면 버린다.
 * 4. 한 공간을 나눈 사각형(같은 space 번호)끼리 맞닿았으면 벽 없이 잇는다.
 *    맞닿은 공용 공간(거실·주방·복도 등) 사이에 문이 없어도 벽 없이 잇는다.
 * 너무 작은 방(벽장·덕트처럼)은 버린다. 남은 문제는 편집 단계의 "확인 필요"가 알려 준다.
 *
 * @param mmPerPixel 이미지 1px이 나타내는 mm
 */
export function toRooms(layout: ScannedLayout, image: Size, mmPerPixel: number): Room[] {
  const xs = alignmentOf(layout.rooms.flatMap(({ x, w }) => [x, x + w]))
  const ys = alignmentOf(layout.rooms.flatMap(({ y, h }) => [y, y + h]))
  const mmX = (value: number) => (value / GRID) * image.width * mmPerPixel
  const mmZ = (value: number) => (value / GRID) * image.height * mmPerPixel
  const inset = WALL_THICKNESS / 2
  const names = uniqueNames(layout.rooms)

  const spaces = new Map<string, number>()
  const rooms = layout.rooms.flatMap((scanned, index): Room[] => {
    const left = round(mmX(xs.get(scanned.x)!) + inset)
    const right = round(mmX(xs.get(scanned.x + scanned.w)!) - inset)
    const top = round(mmZ(ys.get(scanned.y)!) + inset)
    const bottom = round(mmZ(ys.get(scanned.y + scanned.h)!) - inset)
    if (right - left < ROOM_RANGE.min || bottom - top < ROOM_RANGE.min) return []
    const room: Room = {
      id: crypto.randomUUID(),
      name: names[index]!,
      type: roomTypeOf(scanned.name),
      x: left,
      z: top,
      width: right - left,
      depth: bottom - top,
      height: DEFAULT_HEIGHT,
      openings: [],
    }
    const openings = scanned.openings.flatMap(
      ({ type, wall, from, to, hinge, swing, door }): Opening[] => {
        const horizontal = wall === 'north' || wall === 'south'
        const toMm = horizontal ? mmX : mmZ
        const origin = horizontal ? room.x : room.z
        const fitted = fitOpening(
          toMm(from) - origin,
          toMm(to) - origin,
          wallLength(room, wall as WallSide),
        )
        if (!fitted) return []
        const opening: Opening = { type, wall, offset: fitted[0], width: fitted[1] }
        // from·to와 offset은 같은 방향으로 잰다. 그래서 AI의 경첩 쪽을 그대로 쓴다.
        if (type !== 'door') return [opening]
        const doorType = door === 'swing' && opening.width > SWING_MAX ? 'sliding' : door
        // 여닫이는 기본값이라 적지 않는다.
        return [
          doorType && doorType !== 'swing'
            ? { ...opening, hinge, swing, doorType }
            : { ...opening, hinge, swing },
        ]
      },
    )
    if (scanned.space) spaces.set(room.id, scanned.space)
    return [{ ...room, openings: withoutOverlaps(openings) }]
  })
  const sameSpace = (room: Room, other: Room) => {
    const space = spaces.get(room.id)
    return !!space && spaces.get(other.id) === space
  }
  const bothCommon = (room: Room, other: Room) =>
    COMMON_SPACE.test(room.name) && COMMON_SPACE.test(other.name) && !doorBetween(room, other)
  return rooms.map((room) => {
    const openTo = rooms
      .filter(
        (other) =>
          other.id !== room.id &&
          !!sharedEdge(room, other) &&
          (sameSpace(room, other) || bothCommon(room, other)),
      )
      .map(({ id }) => id)
    return openTo.length ? { ...room, openTo } : room
  })
}

/** 맞닿은 두 방의 경계에 문이 있는가. 문은 두 방 중 한쪽에만 적혀 있다. */
function doorBetween(room: Room, other: Room): boolean {
  const doorOn = (owner: Room, neighbor: Room) => {
    const edge = sharedEdge(owner, neighbor)
    return (
      !!edge &&
      owner.openings.some(
        ({ type, wall, offset, width }) =>
          type === 'door' && wall === edge.side && offset < edge.to && edge.from < offset + width,
      )
    )
  }
  return doorOn(room, other) || doorOn(other, room)
}
