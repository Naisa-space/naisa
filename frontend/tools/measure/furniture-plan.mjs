// 가구 성능 측정에 쓰는 배치. 방 9개(3×3)에 카탈로그 가구를 차례로 돌아가며 겹치지 않게 놓는다.
// 같은 가구 수면 언제나 같은 자리에 놓여 고치기 전후를 같은 배치로 비교할 수 있다.

// src/entities/workspace/model/catalog.ts와 같은 순서·치수(mm)
const CATALOG = [
  ['sofa', '3인용 소파', 2200, 900, 840],
  ['armchair', '1인용 소파', 850, 850, 800],
  ['bed', '퀸 침대', 1600, 2100, 1000],
  ['table', '거실 테이블', 1100, 600, 400],
  ['dining', '4인용 식탁', 1400, 800, 740],
  ['desk', '책상', 1200, 600, 730],
  ['chair', '의자', 480, 520, 820],
  ['wardrobe', '옷장', 1200, 600, 2000],
  ['drawer', '서랍장', 800, 450, 1000],
  ['nightstand', '협탁', 450, 400, 500],
  ['vanity', '화장대', 900, 450, 1350],
  ['mirror', '전신 거울', 500, 400, 1600],
  ['hanger', '행거', 1000, 450, 1600],
  ['shelf', '책장', 800, 300, 1600],
  ['tv', 'TV장', 1600, 400, 1250],
  ['fridge', '냉장고', 910, 920, 1790],
  ['washer', '세탁기', 600, 650, 850],
  ['aircon', '스탠드 에어컨', 360, 330, 1800],
  ['shoerack', '신발장', 800, 350, 1100],
  ['lamp', '스탠드 조명', 400, 400, 1550],
  ['plant', '화분', 500, 500, 1200],
  ['box', '이삿짐 상자', 520, 380, 340],
]
const STATUS = ['OWNED', 'PLANNED', 'DISPOSAL']
const ROOM = { width: 5600, depth: 4800, gap: 120, margin: 150 }

/** @returns 워크스페이스 페이지 하나. 가구 번호는 1부터다. */
export function createFurniturePage(count = 100) {
  const rooms = []
  for (let row = 0; row < 3; row++)
    for (let col = 0; col < 3; col++)
      rooms.push({
        id: crypto.randomUUID(),
        name: `방 ${row * 3 + col + 1}`,
        x: col * (ROOM.width + ROOM.gap),
        z: row * (ROOM.depth + ROOM.gap),
        width: ROOM.width,
        depth: ROOM.depth,
        height: 2300,
        openings: [{ type: 'door', wall: row === 0 ? 'south' : 'north', offset: 2400, width: 900 }],
      })

  // 방마다 돌아가며 하나씩 넣고, 방 안에서는 줄을 맞춰 놓는다.
  const furniture = []
  const cursors = rooms.map(() => ({ x: ROOM.margin, z: ROOM.margin, rowDepth: 0 }))
  let kindIndex = 0
  let skipped = 0
  while (furniture.length < count) {
    const [kind, name, width, depth, height] = CATALOG[kindIndex % CATALOG.length]
    const roomIndex = (furniture.length + skipped) % rooms.length
    const room = rooms[roomIndex]
    const cursor = cursors[roomIndex]
    let { x, z, rowDepth } = cursor
    if (x + width > room.width - ROOM.margin) {
      x = ROOM.margin
      z += rowDepth + ROOM.margin
      rowDepth = 0
    }
    if (z + depth > room.depth - ROOM.margin) {
      if (++skipped > rooms.length * 3) throw new Error(`가구 ${count}개를 놓을 자리가 없습니다.`)
      continue
    }
    furniture.push({
      id: crypto.randomUUID(),
      number: furniture.length + 1,
      kind,
      name,
      status: STATUS[furniture.length % STATUS.length],
      width,
      depth,
      height,
      x: room.x + x + width / 2,
      z: room.z + z + depth / 2,
      rotation: 0,
    })
    Object.assign(cursor, { x: x + width + ROOM.margin, z, rowDepth: Math.max(rowDepth, depth) })
    kindIndex++
    skipped = 0
  }
  return { id: crypto.randomUUID(), name: '페이지 1', wallpaper: 'ivory', rooms, furniture }
}

/** 이 브라우저에만 있는 워크스페이스로 저장한다. 화면이 읽는 localStorage 형식과 같다. */
export async function storeLocalWorkspace(page, name, plan) {
  const id = crypto.randomUUID()
  const now = new Date().toISOString()
  await page.evaluate(
    ([id, name, now, plan]) =>
      localStorage.setItem(
        'naisa:workspaces:v1',
        JSON.stringify([{ id, name, createdAt: now, updatedAt: now, pages: [plan] }]),
      ),
    [id, name, now, plan],
  )
  return id
}

/** 3D 화면의 가구 이름표 버튼 */
export const LABEL = 'button[aria-label$=" 선택"][tabindex="-1"]'

/** 가구 이름표가 count개 이상 나오고 두 프레임이 지날 때까지 기다린다. */
export async function waitForLabels(page, count, timeout = 90_000) {
  await page.waitForFunction(
    ([selector, count]) => document.querySelectorAll(selector).length >= count,
    [LABEL, count],
    { timeout },
  )
  await page.evaluate(
    () => new Promise((done) => requestAnimationFrame(() => requestAnimationFrame(done))),
  )
}
