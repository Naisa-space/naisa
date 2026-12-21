// Run with a Vite dev server and disposable local/demo database. Creates projects and test histories.
// node tools/e2e/mibt-v2.mjs <frontend URL> <demo credentials file> [artifact directory]
import assert from 'node:assert/strict'
import { readFileSync, mkdirSync } from 'node:fs'
import { chromium } from 'playwright'

const [base = 'http://localhost:5173', credentialsFile, artifacts = 'mibt-artifacts'] =
  process.argv.slice(2)
assert(credentialsFile, 'Pass the disposable demo credentials file')
mkdirSync(artifacts, { recursive: true })
const credentials = Object.fromEntries(
  readFileSync(credentialsFile, 'utf8')
    .split(/\r?\n/)
    .filter((line) => line && !line.startsWith('#'))
    .map((line) => line.split('=')),
)
const browser = await chromium.launch({ channel: 'chrome', args: ['--no-sandbox'] })
const context = await browser.newContext({ viewport: { width: 1280, height: 900 } })
const page = await context.newPage()
const errors = []
page.on('pageerror', (error) => errors.push(error.message))
const button = (name) => page.getByRole('button', { name, exact: true })
async function api(path, method = 'GET', data) {
  return page.evaluate(
    async ({ path, method, data }) => {
      const { apiClient, getCsrfToken } = await import('/src/shared/api/index.ts')
      const headers = method === 'GET' ? {} : { 'X-XSRF-TOKEN': await getCsrfToken() }
      const response = await apiClient.request({
        url: path,
        method,
        data,
        headers,
        validateStatus: () => true,
      })
      return { status: response.status, body: response.data }
    },
    { path, method, data },
  )
}

try {
  for (let attempt = 0; attempt < 60; attempt++) {
    try {
      if ((await context.request.get(`${base}/api/auth/demo`)).ok()) break
    } catch {
      /* The disposable backend may still be starting. */
    }
    if (attempt === 59) throw new Error('Disposable demo backend is not ready')
    await new Promise((resolve) => setTimeout(resolve, 500))
  }
  await page.goto(`${base}/login`)
  await page.getByLabel('아이디', { exact: true }).fill('demo-user')
  await page.getByLabel('비밀번호', { exact: true }).fill(credentials['demo-user'])
  await button('로그인').click()
  await page.waitForURL((url) => !url.pathname.startsWith('/login'))
  console.log('PASS login')
  await page.goto(`${base}/work-spaces`)
  await button('새 워크스페이스').first().click()
  const projectName = `MIBT v2 브라우저 검증 ${Date.now()}`
  await page.getByLabel('워크스페이스 이름').fill(projectName)
  await button('만들고 이동하기').click()
  await page.waitForURL(/\/work-spaces\/\d+(?:\?|$)/)
  const projectId = Number(new URL(page.url()).pathname.split('/').at(-1))
  console.log('PASS project creation')

  await page.goto(`${base}/mibt`)
  await page.getByRole('link', { name: '간편 검사 시작' }).waitFor()
  await page.getByRole('link', { name: '정밀 검사 시작' }).waitFor()
  await page.getByRole('link', { name: '간편 검사 시작' }).click()
  const quick = (await api('/mibt/questions?mode=QUICK')).body.data
  assert.equal(quick.totalCount, 10)
  assert.equal(quick.testVersion, 1)
  assert(await button('다음').isDisabled())
  await page.getByRole('radio').first().check()
  await button('다음').click()
  await button('이전').click()
  assert(await page.getByRole('radio').first().isChecked(), 'Response survives backward navigation')
  await button('다음').click()
  for (let i = 1; i < 10; i++) {
    await page.getByRole('radio').first().check()
    await button(i === 9 ? '결과 보기' : '다음').click()
  }
  await page.waitForURL(/\/mibt\/results\/\d+$/)
  await page.getByRole('heading', { name: '유형별 취향 일치도' }).waitFor()
  await page.getByRole('link', { name: '정밀 검사로 더 알아보기' }).waitFor()
  const quickId = Number(new URL(page.url()).pathname.split('/').at(-1))
  const quickResult = (await api(`/mibt/results/${quickId}`)).body.data
  console.log('PASS quick completion')
  assert.equal(Object.keys(quickResult.preference.scores).length, 12)
  await page.screenshot({ path: `${artifacts}/mibt-result-desktop.png`, fullPage: true })

  await button('프로젝트 불러오기').click()
  await page.getByLabel('소유한 프로젝트 선택').click()
  await page.getByRole('option', { name: projectName, exact: true }).click()
  await button('선택한 프로젝트에 적용').click()
  await page.getByText('프로젝트의 인테리어 추천 기준으로 저장했어요.', { exact: false }).waitFor()
  assert.equal((await api(`/projects/${projectId}/mibt-preference`)).body.data.id, quickId)
  console.log('PASS project preference apply')

  // Check current-question-only loading before explicitly requesting the complete image inventory.
  const imageRequests = new Set()
  page.on('request', (request) => {
    if (/\/mibt\/images\/v2\/D\d\d_/.test(request.url())) imageRequests.add(request.url())
  })
  await page.setViewportSize({ width: 375, height: 812 })
  await page.getByRole('link', { name: '정밀 검사로 더 알아보기' }).click()
  await page.getByRole('radio').first().waitFor()
  const detailed = (await api('/mibt/questions?mode=DETAILED')).body.data
  assert.equal(detailed.totalCount, 30)
  assert.equal(detailed.version, 'detailed-v2')
  assert.equal(detailed.testVersion, 2)
  assert(
    [...imageRequests].every((url) => /D01_/.test(url)),
    'Only current question images load initially',
  )
  const cards = await page.locator('fieldset label').evaluateAll((labels) =>
    labels.map((label) => {
      const { x, y, width } = label.getBoundingClientRect()
      return { x, y, width }
    }),
  )
  assert.equal(cards[0].y, cards[1].y)
  assert(cards[2].y > cards[0].y, 'Mobile image cards form two rows')
  assert(cards[1].x > cards[0].x, 'Mobile image cards form two columns')
  assert(
    await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
    'No mobile horizontal overflow',
  )
  await page.screenshot({ path: `${artifacts}/mibt-question-mobile.png`, fullPage: true })

  // A failed image keeps the option selectable by its description.
  await page.route('**/mibt/images/v2/D02_A.webp', (route) => route.abort())
  await page.getByRole('radio').first().check()
  await button('다음').click()
  await page.getByText('이미지를 불러오지 못했어요.', { exact: false }).waitFor()
  await page.getByRole('radio').first().check()
  await button('이전').click()
  assert(await page.getByRole('radio').first().isChecked())
  await button('다음').click()
  assert(await page.getByRole('radio').first().isChecked())
  await button('다음').click()
  for (let i = 2; i < 30; i++) {
    assert.equal(await page.getByRole('radio').count(), 4)
    await page.getByRole('radio').first().check()
    if (i < 29) await button('다음').click()
  }

  // Fail one submission, verify answers survive, then double-click while the real request waits.
  let submissions = 0
  await page.route('**/api/mibt/results', async (route) => {
    if (route.request().method() !== 'POST') return route.continue()
    submissions++
    if (submissions === 1)
      return route.fulfill({
        status: 503,
        contentType: 'application/json',
        body: JSON.stringify({
          success: false,
          error: { code: 'TEST_RETRY', message: '제출 재시도 검증' },
        }),
      })
    await new Promise((resolve) => setTimeout(resolve, 300))
    await route.continue()
  })
  await button('결과 보기').click()
  await page.getByText('제출 재시도 검증').waitFor()
  assert(await page.getByRole('radio').first().isChecked())
  await button('결과 보기').dblclick()
  await page.waitForURL(/\/mibt\/results\/\d+$/)
  assert.equal(submissions, 2, 'Only one request on the successful double-click')
  await page.getByRole('heading', { name: '유형별 취향 일치도' }).waitFor()
  assert(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth))
  await page.screenshot({ path: `${artifacts}/mibt-result-mobile.png`, fullPage: true })
  const detailedId = Number(new URL(page.url()).pathname.split('/').at(-1))
  const detailedResult = (await api(`/mibt/results/${detailedId}`)).body.data
  assert.equal(detailedResult.testVersion, 2)
  assert.equal(detailedResult.preference.scores.M01, 90)
  assert.deepEqual(
    (await api(`/mibt/results/${quickId}`)).body.data,
    quickResult,
    'Retest preserves previous result',
  )
  assert.equal(
    (await api(`/projects/${projectId}/mibt-preference`)).body.data.id,
    quickId,
    'Retest never changes applied project preference',
  )
  assert((await api('/mibt/results')).body.data.length >= 2)

  const options = detailed.questions.flatMap((q) => q.options).filter((o) => o.imageUrl)
  assert.equal(options.length, 72)
  for (const option of options) {
    assert.equal(option.imageUrl, `/mibt/images/v2/${option.id}.webp`)
    const response = await context.request.get(`${base}${option.imageUrl}`)
    assert.equal(response.status(), 200)
    assert.match(response.headers()['content-type'], /image\/webp/)
  }
  const types = (await api('/mibt/types')).body.data
  assert.equal(types.length, 12)
  for (const type of types) {
    const response = await context.request.get(`${base}${type.imageUrl}`)
    assert.equal(response.status(), 200)
    assert(type.materials.length > 0)
  }

  // Exercise joint representative rendering using an explicit server fixture response.
  const joint = structuredClone(detailedResult)
  joint.resultType = null
  joint.recommendation = null
  joint.tiedTypes = ['M01', 'M03']
  joint.preference.primaryTypes = types.filter((type) => joint.tiedTypes.includes(type.id))
  await page.route(`**/api/mibt/results/${detailedId}`, (route) =>
    route.fulfill({
      contentType: 'application/json',
      body: JSON.stringify({ success: true, data: joint }),
    }),
  )
  await page.reload()
  await page.getByRole('heading', { name: '나의 공동 대표 취향' }).waitFor()
  for (const type of joint.preference.primaryTypes)
    await page.getByRole('heading', { name: type.name }).waitFor()
  await page.screenshot({ path: `${artifacts}/mibt-joint-mobile.png`, fullPage: true })
  assert.deepEqual(errors, [])
  console.log(
    JSON.stringify({
      quick: 'passed',
      detailed: 'passed',
      history: 'passed',
      projectApply: 'passed',
      mobile: '375px passed',
      imageOptions: 72,
      typeImages: 12,
      retryAndDuplicateSubmit: 'passed',
      jointRendering: 'passed',
    }),
  )
} catch (error) {
  await page.screenshot({ path: `${artifacts}/mibt-failure.png`, fullPage: true })
  console.error('Page:', page.url(), 'Browser errors:', errors)
  throw error
} finally {
  await browser.close()
}
