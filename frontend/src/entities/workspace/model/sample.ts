import { FURNITURE_CATALOG } from './catalog'
import type { Furniture, FurnitureKind, FurnitureStatus, Room, Rotation } from './types'

const place = (
  kind: FurnitureKind,
  x: number,
  z: number,
  rotation: Rotation = 0,
  status: FurnitureStatus = 'OWNED',
) => ({ kind, x, z, rotation, status })

/** 처음 써 보는 사람을 위한 예시 평면도(거실 + 침실) */
export function createSamplePlan(): { rooms: Room[]; furniture: Furniture[] } {
  const rooms: Room[] = [
    {
      id: crypto.randomUUID(),
      name: '거실',
      x: 0,
      z: 0,
      width: 4600,
      depth: 3900,
      height: 2300,
      openings: [
        { type: 'window', wall: 'north', offset: 900, width: 2400 },
        { type: 'door', wall: 'south', offset: 3400, width: 900 },
      ],
    },
    {
      id: crypto.randomUUID(),
      name: '침실',
      x: 4720,
      z: 0,
      width: 3300,
      depth: 3900,
      height: 2300,
      openings: [
        { type: 'window', wall: 'north', offset: 800, width: 1600 },
        { type: 'door', wall: 'south', offset: 300, width: 850 },
      ],
    },
  ]

  const furniture = [
    place('sofa', 500, 1950, 270),
    place('rug', 2100, 1950, 90),
    place('table', 1950, 1950, 90, 'PLANNED'),
    place('tv', 4360, 1700, 90),
    place('plant', 350, 400),
    place('lamp', 350, 3450, 0, 'PLANNED'),
    place('bed', 6500, 1150),
    place('wardrobe', 7680, 3050, 90),
    place('shelf', 4910, 1500, 270, 'DISPOSAL'),
  ].map((item, index): Furniture => {
    const base = FURNITURE_CATALOG.find(({ kind }) => kind === item.kind)!
    return { ...base, ...item, id: crypto.randomUUID(), number: index + 1 }
  })

  return { rooms, furniture }
}
