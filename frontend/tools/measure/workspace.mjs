// 같은 집의 두 번째 배치안을 만들고 오가는 비용을 잰다. 결과는 JSON으로 출력한다.
// 사용법: node tools/measure/workspace.mjs <주소> <workspaces|pages> [전환 횟수]
//   workspaces: 배치안마다 워크스페이스를 만드는 이전 구조, pages: 워크스페이스 안의 페이지
import { chromium } from 'playwright'

const [url, mode, rounds = '20'] = process.argv.slice(2)
const FURNITURE = ['3인용 소파', '퀸 침대', '거실 테이블']
const EXTRA = '책상'
const SIZE = { width: 1000, height: 800 }

const browser = await chromium.launch({ channel: 'chrome' })
const page = await browser.newPage({ viewport: { width: 1440, height: 900 } })
await page.setContent(
  `<svg width="${SIZE.width}" height="${SIZE.height}" style="background:#fff" fill="none" stroke="#222" stroke-width="12"><path d="M94 94H898V496H556V708H94ZM556 94V496M94 496H556"/></svg>`,
)
const plan = await page.locator('svg').screenshot()

// 클릭, 끌기, 입력, 파일 선택을 각각 조작 1번으로 센다.
let actions = 0
const act = async (run) => {
  actions += 1
  await run
}
const button = (name) => page.getByRole('button', { name, exact: true })
const click = (name) => act(button(name).click())
const fill = (label, value) => act(page.getByRole('dialog').getByLabel(label).fill(value))
const drag = async (name, from, to) => {
  const box = await page.getByRole('img', { name }).boundingBox()
  const at = ([x, y]) => [
    box.x + (x / SIZE.width) * box.width,
    box.y + (y / SIZE.height) * box.height,
  ]
  await page.mouse.move(...at(from))
  await page.mouse.down()
  await page.mouse.move(...at([(from[0] + to[0]) / 2, (from[1] + to[1]) / 2]))
  await page.mouse.move(...at(to))
  await act(page.mouse.up())
}

/** 방 3개, 문 3개, 창 2개인 평면도를 이미지로 등록하고 가구 3개를 놓는다. */
async function registerHome(name) {
  if (mode === 'workspaces') await fill('워크스페이스 이름', name)
  await act(
    page
      .getByLabel('평면도 이미지')
      .setInputFiles({ name: 'plan.png', mimeType: 'image/png', buffer: plan }),
  )
  await page.getByAltText('선택한 평면도').waitFor()
  await click('다음')
  await drag(/기준 길이/, [100, 100], [550, 102])
  await fill('선의 실제 길이(mm)', '4500')
  await click('다음')
  const rooms = [
    ['거실', [100, 100], [550, 490]],
    ['침실', [562, 101], [892, 491]],
    ['주방', [101, 502], [549, 702]],
  ]
  for (const [room, from, to] of rooms) {
    await drag(/방과 문/, from, to)
    await fill('방 이름', room)
  }
  await click('문')
  for (const point of [
    [562, 400],
    [340, 502],
    [101, 600],
  ])
    await drag(/방과 문/, point, point)
  await click('창')
  for (const point of [
    [300, 100],
    [720, 100],
  ])
    await drag(/방과 문/, point, point)
  await act(page.getByRole('dialog').locator('button.btn').last().click())
  await page.getByRole('dialog').waitFor({ state: 'hidden' })
  for (const item of FURNITURE) await addFurniture(item)
}

async function addFurniture(name) {
  const back = button('목록')
  if (await back.isVisible()) await click('목록')
  await click(`${name} 추가`)
  await page.waitForTimeout(200)
}

const layouts = () =>
  page.evaluate(() =>
    JSON.parse(localStorage.getItem('naisa:workspaces:v1')).flatMap((w) =>
      (w.pages ?? [w]).map((p) => ({
        rooms: p.rooms.map((r) => [r.name, r.width, r.depth, r.openings.length]),
        furniture: p.furniture.map((f) => f.name),
      })),
    ),
  )

await page.goto(`${url}/work-spaces/new`)
// 이전 구조에서는 등록 창이 바로 열리고, 페이지 구조에서는 버튼으로 연다.
if (mode === 'pages') await click('평면도 이미지 등록')
await page.getByRole('dialog').waitFor()
await registerHome('첫 번째 안')
await page.waitForTimeout(1000)

actions = 0
if (mode === 'workspaces') {
  await act(page.getByRole('link', { name: 'work-spaces', exact: true }).click())
  await act(page.getByRole('link', { name: '새 평면도 등록' }).click())
  await registerHome('두 번째 안')
} else {
  await click('페이지 1 복제')
}
await page.waitForTimeout(1000)
const createActions = actions
const saved = await layouts()
const same = saved.length === 2 && JSON.stringify(saved[0]) === JSON.stringify(saved[1])

// 두 번째 안에만 있는 가구의 3D 이름표가 보일 때까지를 전환 시간으로 본다.
await addFurniture(EXTRA)
await page.waitForTimeout(1000)
const marker = page.getByRole('button', { name: new RegExp(`${EXTRA} 선택$`) })
await marker.waitFor()
const open = async (first) => {
  if (mode === 'workspaces') {
    await act(page.getByRole('link', { name: 'work-spaces', exact: true }).click())
    const name = first ? '첫 번째 안' : '두 번째 안'
    await act(page.getByRole('link', { name, exact: true }).click())
  } else {
    const name = first ? '페이지 1' : '페이지 1 복사본'
    const list = page.getByRole('navigation', { name: '페이지' })
    await act(list.getByText(name, { exact: true }).click())
  }
}
const times = []
let switchActions = 0
for (let round = 0; round < Number(rounds); round += 1) {
  await open(true)
  await marker.waitFor({ state: 'hidden' })
  await page.waitForTimeout(500)
  actions = 0
  const start = performance.now()
  await open(false)
  await marker.waitFor()
  times.push(Math.round(performance.now() - start))
  switchActions = actions
  await page.waitForTimeout(500)
}
times.sort((a, b) => a - b)
const median = (times[(times.length - 1) >> 1] + times[times.length >> 1]) / 2
console.log(
  JSON.stringify({
    mode,
    chrome: browser.version(),
    sameLayout: same,
    createActions,
    switchActions,
    switchMs: { runs: times.length, median, min: times[0], max: times.at(-1) },
  }),
)
await browser.close()
