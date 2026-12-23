// Uses a new disposable account every run; never withdraws a shared demo or real account.
// Run with bootTestRun (test profile) + Vite: node tools/e2e/withdrawal.mjs [frontend] [screenshots]
import assert from 'node:assert/strict'
import { mkdirSync } from 'node:fs'
import { randomUUID } from 'node:crypto'
import { chromium } from 'playwright'
import WebSocket from 'ws'

const [base = 'http://localhost:5173', shots] = process.argv.slice(2)
if (shots) mkdirSync(shots, { recursive: true })
const browser = await chromium.launch({ channel: 'chrome' })
const context = await browser.newContext({ viewport: { width: 1280, height: 900 } })
const page = await context.newPage()
const errors = []
page.on('pageerror', (error) => errors.push(error.message))
const loginId = `e${randomUUID().replaceAll('-', '').slice(0, 12)}`
const password = 'Withdraw-test-123!'
const csrf = async () => (await (await context.request.get(`${base}/api/auth/csrf`)).json()).data.token
let access
let workspaceSocket
async function api(method, path, data, token = access) {
  return context.request.fetch(`${base}/api${path}`, {
    method, data, headers: { ...(token ? { Authorization: `Bearer ${token}` } : {}), 'X-XSRF-TOKEN': await csrf() },
  })
}
const shot = async (name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })

try {
  const signup = await api('POST', '/auth/signup', { loginId, password })
  assert.equal(signup.status(), 201)
  access = (await signup.json()).data.accessToken
  await api('PUT', '/users/me', { displayName: '나이사' })
  await api('POST', '/mibt/onboarding/skip')
  const refreshCookie = (await context.cookies()).find((cookie) => cookie.name === 'NAISA_REFRESH')
  assert(refreshCookie)
  const oldAccess = access
  const projectResponse = await api('POST', '/projects', { name: '탈퇴 검증 보존 작업', createKey: randomUUID() })
  assert.equal(projectResponse.status(), 200)
  const project = (await projectResponse.json()).data
  workspaceSocket = new WebSocket(`${base.replace('http', 'ws')}/api/workspaces/${project.id}/socket`,
    ['naisa', `naisa.jwt.${access}`], { origin: base })
  await new Promise((resolve, reject) => {
    workspaceSocket.on('message', (data) => { if (JSON.parse(String(data)).type === 'init') resolve() })
    workspaceSocket.on('error', reject)
  })
  const socketClosed = new Promise((resolve) => workspaceSocket.once('close', (code) => resolve(code)))
  const inquiryResponse = await api('POST', '/inquiries', { category: 'QUESTION', title: '탈퇴 전 이력', content: '전용 계정의 보존 확인', workspaceId: project.id })
  assert.equal(inquiryResponse.status(), 201)
  const inquiryId = (await inquiryResponse.json()).data.id
  await page.goto(`${base}/mypage`)
  let withdrawalCalls = 0
  page.on('request', (request) => { if (request.url().endsWith('/api/users/me/withdrawal')) withdrawalCalls++ })
  const open = () => page.getByRole('button', { name: '회원탈퇴', exact: true }).click()
  await open()
  const modal = page.getByRole('dialog', { name: '회원탈퇴 확인' })
  await modal.waitFor()
  assert.equal(withdrawalCalls, 0, 'opening only displays the modal')
  const field = modal.getByLabel('탈퇴 확인 문구')
  const confirm = modal.getByRole('button', { name: '탈퇴 확정', exact: true })
  for (const phrase of ['나이사 탈퇴하겠습니다', '나이사  탈퇴하겠습니다.', '나이사 탈퇴하겠습니다. ', '다른이름 탈퇴하겠습니다.']) {
    await field.fill(phrase)
    assert(await confirm.isDisabled())
  }
  await field.fill('나이사 탈퇴하겠습니다.')
  assert(await confirm.isEnabled())
  await field.press('Enter')
  assert.equal(withdrawalCalls, 0, 'typing and Enter do not confirm withdrawal')
  await modal.getByRole('button', { name: '취소' }).click()
  await open()
  assert.equal(await field.inputValue(), '')
  await field.fill('나이사 탈퇴하겠습니다.')
  await modal.getByRole('button', { name: '닫기' }).click()
  await open()
  assert.equal(await field.inputValue(), '')
  assert.equal(withdrawalCalls, 0)
  console.log('PASS modal only, exact punctuation and whitespace, Enter, cancel/close reset')

  const wrong = await api('POST', '/users/me/withdrawal', { confirmation: '나이사 탈퇴하겠습니다' })
  assert.equal(wrong.status(), 400)
  assert.equal((await wrong.json()).error.code, 'USER_WITHDRAWAL_400')
  // Simulate a nickname changed in another tab after this modal was opened.
  await api('PUT', '/users/me', { displayName: '새 닉네임' })
  await field.fill('나이사 탈퇴하겠습니다.')
  await confirm.click()
  await modal.getByText('현재 닉네임과 띄어쓰기·마지막 마침표를 포함한 탈퇴 확인 문구가 정확히 일치해야 합니다.').waitFor()
  assert.equal(await field.inputValue(), '나이사 탈퇴하겠습니다.')
  assert.equal((await api('GET', '/users/me')).status(), 200)
  await shot('01-withdrawal-rejected')
  console.log('PASS direct API validation and current server nickname; modal retains errors and input')

  await page.reload()
  await open()
  await field.fill('새 닉네임 탈퇴하겠습니다.')
  await shot('02-withdrawal-confirmation')
  const before = withdrawalCalls
  const completed = page.waitForResponse((response) => response.url().endsWith('/api/users/me/withdrawal') && response.status() === 204)
  await confirm.dblclick()
  await completed
  await page.waitForURL((url) => url.pathname === '/')
  assert.equal(await Promise.race([socketClosed, new Promise((resolve) => setTimeout(() => resolve('timeout'), 5000))]), 4403,
    'withdrawal closes an already open workspace connection after commit')
  assert.equal(withdrawalCalls, before + 1, 'duplicate confirmation cannot send a second request')
  await page.getByRole('link', { name: '로그인', exact: true }).waitFor()
  assert(!(await context.cookies()).some((cookie) => ['NAISA_REFRESH', 'NAISA_ACCESS_HANDOFF', 'JSESSIONID'].includes(cookie.name)))
  assert.equal((await api('GET', '/users/me', undefined, oldAccess)).status(), 401)
  assert.equal((await api('GET', '/projects', undefined, oldAccess)).status(), 401)
  assert.equal((await api('POST', '/auth/login', { loginId, password })).status(), 401)
  await context.addCookies([{ ...refreshCookie, expires: Math.floor(Date.now() / 1000) + 3600 }])
  assert.equal((await api('POST', '/auth/refresh')).status(), 401)
  // The separate test admin can still see the retained inquiry and workspace.
  const adminLogin = await context.request.get(`${base.replace(':5173', ':8080')}/test/login/3`)
  const adminAccess = (await adminLogin.json()).accessToken
  const retained = await api('GET', `/admin/inquiries/${inquiryId}/workspace`, undefined, adminAccess)
  assert.equal(retained.status(), 200)
  assert.equal((await retained.json()).data.workspaceId, project.id)
  assert.deepEqual(errors, [])
  console.log('PASS dedicated account withdrawal, home/logout, cookies, old access/refresh/login rejection and retained workspace/inquiry')
} finally {
  workspaceSocket?.terminate()
  await browser.close()
}
