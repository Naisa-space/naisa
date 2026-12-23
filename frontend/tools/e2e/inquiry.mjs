// Real FE/BE verification; run bootTestRun with inquiry-users.sql and Vite first.
// node tools/e2e/inquiry.mjs http://localhost:5173 http://localhost:8080 ../docs/assets/inquiry
import assert from 'node:assert/strict'
import { mkdirSync } from 'node:fs'
import { randomUUID } from 'node:crypto'
import { chromium } from 'playwright'
import WebSocket from 'ws'
import { openSession } from './support/quote-session.mjs'

const [base = 'http://localhost:5173', backend = 'http://localhost:8080', shots] = process.argv.slice(2)
if (shots) mkdirSync(shots, { recursive: true })
const browser = await chromium.launch({ channel: 'chrome', args: ['--enable-unsafe-swiftshader'] })
const errors = []
const owner = await openSession(browser, backend, 1)
const other = await openSession(browser, backend, 2)
const admin = await openSession(browser, backend, 3)
for (const session of [owner, other, admin]) session.page.on('pageerror', (error) => errors.push(error.message))
const shot = async (page, name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })

async function request(page, method, path, data) {
  return page.evaluate(async ({ method, path, data }) => {
    const { apiClient, getCsrfToken } = await import('/src/shared/api/index.ts')
    const response = await apiClient.request({ url: path, method, data,
      headers: { 'X-XSRF-TOKEN': await getCsrfToken() }, validateStatus: () => true })
    return { status: response.status, body: response.data }
  }, { method, path, data })
}

try {
  const created = await owner.call('POST', '/projects', { name: '문의 첨부 검증 워크스페이스', createKey: randomUUID() })
  assert.equal(created.status, 200)
  const workspaceId = created.data.workspaceId
  await owner.page.goto(`${base}/work-spaces/${workspaceId}`)
  await owner.button('예시 평면도로 시작하기').click()
  await owner.page.getByText('서버에 저장됨', { exact: true }).waitFor()
  const png = await owner.page.evaluate(() => {
    const canvas = document.createElement('canvas')
    canvas.width = 320; canvas.height = 200
    const ctx = canvas.getContext('2d')
    ctx.fillStyle = '#d4e6ce'; ctx.fillRect(0, 0, 320, 200)
    ctx.fillStyle = '#205241'; ctx.font = '24px sans-serif'; ctx.fillText('Inquiry photo', 65, 105)
    return canvas.toDataURL('image/png').split(',')[1]
  })
  const photo = { name: 'inquiry.png', mimeType: 'image/png', buffer: Buffer.from(png, 'base64') }
  await owner.page.evaluate(async ({ png, workspaceId }) => {
    const { saveFloorPlanImage } = await import('/src/entities/workspace/index.ts')
    const { useLayoutEditorStore } = await import('/src/features/edit-layout/index.ts')
    const editor = useLayoutEditorStore()
    const imageId = crypto.randomUUID()
    const image = new Blob([Uint8Array.from(atob(png), (char) => char.charCodeAt(0))], { type: 'image/png' })
    await saveFloorPlanImage(String(workspaceId), imageId, image)
    editor.applyFloorPlan({ floorPlan: { imageId, width: 12000, depth: 9000 }, rooms: JSON.parse(JSON.stringify(editor.rooms)) })
  }, { png, workspaceId })
  await owner.page.getByText('서버에 저장됨', { exact: true }).waitFor()
  await owner.page.getByRole('link', { name: '문의하기', exact: true }).click()
  await owner.page.getByLabel('관련 워크스페이스 (선택)').getByText('문의 첨부 검증 워크스페이스').waitFor()
  await owner.page.getByLabel('사진 첨부 (선택)').setInputFiles(photo)
  await owner.page.getByAltText('첨부 사진 1 미리보기').waitFor()
  await owner.button('사진 1 제거').click()
  assert.equal(await owner.page.getByAltText('첨부 사진 1 미리보기').count(), 0)
  await owner.page.getByLabel('사진 첨부 (선택)').setInputFiles(photo)
  await owner.page.getByLabel('제목', { exact: true }).fill('사진과 배치를 함께 확인해 주세요')
  await owner.page.getByLabel('내용', { exact: true }).fill('저장된 평면도와 가구 배치를 첨부 사진과 함께 확인해 주세요.')
  await shot(owner.page, '01-user-attachment')
  const submitted = owner.page.waitForResponse((response) => response.url().endsWith('/api/inquiries') && response.request().method() === 'POST')
  await owner.button('문의 보내기').click()
  const receipt = await submitted
  assert.equal(receipt.status(), 201)
  const inquiryId = (await receipt.json()).data.id
  await owner.page.getByText('문의를 보냈어요. 고마워요!').waitFor()
  console.log('PASS real form: default workspace, preview, remove, submit multipart')

  await admin.page.goto(`${base}/admin/inquiries`)
  const detail = admin.page.getByTestId(`inquiry-${inquiryId}`)
  await detail.locator('summary').click()
  const adminPhoto = detail.getByAltText('문의 첨부 사진 1')
  await adminPhoto.waitFor()
  await adminPhoto.evaluate((image) => image.decode())
  await shot(admin.page, '02-admin-detail')
  const photos = (await owner.call('GET', `/inquiries/${inquiryId}/photos`)).data
  const photoPath = `/inquiries/${inquiryId}/photos/${photos[0].id}`
  await other.page.goto(`${base}/inquiry`)
  assert.equal((await request(other.page, 'GET', photoPath)).status, 403)
  assert.equal((await request(other.page, 'GET', `/admin/inquiries/${inquiryId}/workspace`)).status, 403)
  assert.equal((await request(other.page, 'POST', '/inquiries', { category: 'BUG', title: '타인 연결', content: '차단 확인', workspaceId })).status, 403)
  console.log('PASS private photo ownership and inquiry workspace authorization')

  const sockets = []
  admin.page.on('websocket', (socket) => sockets.push(socket.url()))
  await detail.getByRole('link', { name: '워크스페이스 보기' }).click()
  await admin.page.getByRole('heading', { name: `문의 #${inquiryId} 워크스페이스` }).waitFor()
  const canvas = admin.page.locator('canvas')
  await canvas.waitFor()
  const initial = (await request(admin.page, 'GET', `/admin/inquiries/${inquiryId}/workspace`)).body.data
  await admin.page.getByAltText('저장된 평면도', { exact: true }).evaluate((image) => image.decode())
  assert(initial.pages[0].rooms.length > 0)
  assert(initial.pages[0].furniture.length > 0)
  const before = await canvas.screenshot()
  const bounds = await canvas.boundingBox()
  await admin.page.mouse.move(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2)
  await admin.page.mouse.down()
  await admin.page.mouse.move(bounds.x + bounds.width / 2 + 150, bounds.y + bounds.height / 2 + 30, { steps: 12 })
  await admin.page.mouse.up()
  await admin.page.mouse.wheel(0, -250)
  await admin.page.waitForTimeout(500)
  assert.notDeepEqual(await canvas.screenshot(), before, 'camera changes the rendered view')
  for (const name of ['저장', '초대', '공유', '가구 추가']) assert.equal(await admin.page.getByRole('button', { name, exact: true }).count(), 0)
  assert.equal(sockets.length, 0, 'read-only route never joins a realtime session')
  await shot(admin.page, '03-read-only-workspace')
  for (const [method, path, data] of [
    ['PUT', `/projects/${workspaceId}`, { name: '수정 침입' }],
    ['POST', `/projects/${workspaceId}/versions`, { name: '침입' }],
    ['PUT', `/projects/${workspaceId}/invite-link`, { role: 'EDITOR', passwordRequired: false }],
    ['POST', `/projects/${workspaceId}/layout-shares`, { versionId: 1 }],
  ]) assert.equal((await request(admin.page, method, path, data)).status, 403, path)

  const login = await (await admin.context.request.get(`${backend}/test/login/3`)).json()
  await new Promise((resolve, reject) => {
    const socket = new WebSocket(`${backend.replace('http', 'ws')}/api/workspaces/${workspaceId}/socket`,
      ['naisa', `naisa.jwt.${login.accessToken}`], { origin: base })
    socket.on('open', () => { socket.close(); reject(new Error('Admin support access unexpectedly opened a socket')) })
    socket.on('unexpected-response', (_request, response) => {
      try { assert.equal(response.statusCode, 403); response.resume(); resolve(); socket.terminate() } catch (error) { reject(error) }
    })
    socket.on('error', reject)
  })
  assert.deepEqual((await request(admin.page, 'GET', `/admin/inquiries/${inquiryId}/workspace`)).body.data, initial)
  console.log('PASS 3D camera controls, no editing UI/session, server mutation and WebSocket rejection')

  // A VIEWER can attach an accessible workspace, but gets no additional editing rights.
  await owner.context.request.get(`${backend}/test/projects/${workspaceId}/members/2/VIEWER`)
  const viewerInquiry = await other.call('POST', '/inquiries', { category: 'QUESTION', title: '조회자 문의', content: '보기 권한 연결', workspaceId })
  assert.equal(viewerInquiry.status, 201)
  const plain = await owner.call('POST', '/inquiries', { category: 'QUESTION', title: '첨부 없는 문의', content: '선택 사항 확인' })
  assert.equal(plain.status, 201)
  assert.equal((await admin.call('GET', `/admin/inquiries/${plain.data.id}/workspace`)).status, 404)
  assert.deepEqual((await owner.call('GET', `/inquiries/${plain.data.id}/photos`)).data, [])
  const deleted = await request(owner.page, 'DELETE', `/projects/${workspaceId}`)
  assert.equal(deleted.status, 200)
  await admin.page.reload()
  await admin.page.getByText('연결된 워크스페이스가 없거나 삭제되었어요.').waitFor()
  const afterDeletion = (await admin.call('GET', `/admin/inquiries/${inquiryId}`)).data
  assert.equal(afterDeletion.workspaceAvailable, false)
  assert.equal(afterDeletion.photoCount, 1)
  await admin.page.goto(`${base}/admin/inquiries`)
  await admin.page.getByTestId(`inquiry-${inquiryId}`).locator('summary').click()
  await admin.page.getByAltText('문의 첨부 사진 1').evaluate((image) => image.decode())
  await admin.page.getByTestId(`inquiry-${inquiryId}`).getByText('연결한 워크스페이스가 삭제되었어요.').waitFor()
  await admin.page.setViewportSize({ width: 390, height: 844 })
  await shot(admin.page, '04-deleted-workspace-mobile')
  assert.deepEqual(errors, [])
  console.log('PASS viewer attachment, optional attachments, deleted workspace and retained private photo')
} finally {
  await browser.close()
}
