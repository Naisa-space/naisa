// FE rendering verification with deterministic HTTP history and a controlled SSE byte stream.
// Start Vite, then: node tools/e2e/chat-markdown.mjs http://127.0.0.1:5173 ../docs/assets/chat-markdown
import assert from 'node:assert/strict'
import { mkdirSync } from 'node:fs'
import { chromium } from 'playwright'

const [base = 'http://127.0.0.1:5173', shots] = process.argv.slice(2)
if (shots) mkdirSync(shots, { recursive: true })
const browser = await chromium.launch({ channel: 'chrome' })
const page = await browser.newPage({ viewport: { width: 900, height: 850 } })
const errors = []
page.on('pageerror', (error) => errors.push(error.message))
const question = '## 질문은 **일반 텍스트**'
const parts = [
  '## 소파 배치 추천\n\n*',
  '*창가에서 한 칸 띄우기*',
  '*\n\n1. 소파를 옮겨요.\n2. 문 앞을 비워요.\n\n*동선 확보*\n\n- 통로 확인\n\n> 치수를 확인해 주세요.\n\n`2200 mm`\n\n[자료](https://example.com)\n\n`',
  '``js\nconst width = 2200\n',
  '`',
  '``\n\n<script>window.markdownExecuted = true</script>\n<img src=x onerror="window.markdownExecuted=true">\n\n[위험](javascript:alert%281%29) [데이터](data:text/html,test) [파일](file:///tmp/test) [상대](/admin)\n\n',
  `https://example.com/${'long-path'.repeat(40)}\n\n\`\`\`\n${'long_code_'.repeat(50)}\n\`\`\``,
]
const raw = parts.join('')
const source = {
  docId: 'sample',
  title: '배치 참고 문서',
  section: '소파',
  url: 'https://example.com/source',
}
let projectCreated = false
let projectSaved = false
const conversation = {
  id: 3,
  projectId: 2,
  title: '소파 배치 상담',
  createdAt: '2026-12-23T00:00:00Z',
  updatedAt: '2026-12-23T00:00:00Z',
}

await page.route('**/api/**', async (route) => {
  const path = new URL(route.request().url()).pathname
  if (!path.startsWith('/api/')) return route.continue()
  let data = {}
  if (path.endsWith('/auth/csrf')) data = { token: 'test-csrf' }
  else if (path.endsWith('/auth/refresh'))
    data = { accessToken: 'test.eyJzdWIiOiI3In0.test', expiresIn: 3600, tokenType: 'Bearer' }
  else if (path.endsWith('/users/me'))
    data = {
      id: 7,
      displayName: '렌더링 검증',
      signupCompleted: true,
      mibtOnboardingStatus: 'SKIPPED',
      role: 'USER',
    }
  else if (path.endsWith('/ai/conversations')) {
    if (route.request().method() === 'POST') {
      projectCreated = true
      data = conversation
    } else data = { content: projectCreated ? [conversation] : [] }
  } else if (path.endsWith('/conversations/3/messages'))
    data = {
      content: projectSaved
        ? [
            { id: 8, role: 'USER', status: 'COMPLETED', content: question },
            { id: 9, role: 'ASSISTANT', status: 'COMPLETED', content: raw },
          ]
        : [],
    }
  else if (path.endsWith('/projects')) data = { content: [] }
  await route.fulfill({ json: { success: true, data } })
})

async function mount(mode) {
  await page.evaluate(async (mode) => {
    window.markdownTestApp?.unmount()
    document.getElementById('markdown-test')?.remove()
    document.getElementById('app').style.display = 'none'
    const [{ createApp, h }, { createPinia }, { useAuthStore }, { ensureAccessToken }] =
      await Promise.all([
        import('/node_modules/.vite/deps/vue.js'),
        import('/node_modules/.vite/deps/pinia.js'),
        import('/src/entities/user/index.ts'),
        import('/src/shared/api/index.ts'),
      ])
    await ensureAccessToken()
    const pinia = createPinia()
    useAuthStore(pinia).setUser({ id: 7, displayName: '렌더링 검증', role: 'USER' })
    const component = await import(
      mode === 'general'
        ? '/src/widgets/workspace-panel/ui/GeneralChatPanel.vue'
        : '/src/widgets/workspace-panel/ui/ChatPanel.vue'
    )
    const container = document.createElement('main')
    container.id = 'markdown-test'
    container.style.cssText =
      'width:min(420px,100vw);height:800px;max-height:100dvh;margin:auto;background:white'
    document.body.append(container)
    window.markdownTestApp = createApp({
      render: () => h(component.default, mode === 'project' ? { projectId: 2 } : {}),
    })
    window.markdownTestApp.use(pinia).mount(container)
    if (!window.originalMarkdownFetch) {
      window.originalMarkdownFetch = window.fetch
      window.fetch = (input, init) => {
        if (!String(input).endsWith('messages:stream'))
          return window.originalMarkdownFetch(input, init)
        return Promise.resolve(
          new Response(
            new ReadableStream({
              start(controller) {
                window.markdownStream = controller
              },
            }),
            { headers: { 'Content-Type': 'text/event-stream' } },
          ),
        )
      }
    }
  }, mode)
}

async function event(type, value) {
  await page.evaluate(
    ({ type, value }) => {
      const bytes = new TextEncoder().encode(`event: ${type}\ndata: ${JSON.stringify(value)}\n\n`)
      // Split within UTF-8 bytes too, so TextDecoder and SSE framing are exercised.
      for (let index = 0; index < bytes.length; index += 7)
        window.markdownStream.enqueue(bytes.slice(index, index + 7))
    },
    { type, value },
  )
}

const root = () => page.locator('#markdown-test')
const answer = () => root().getByRole('article', { name: '남이사 답변' })
async function checkAnswer() {
  await answer().getByRole('heading', { level: 2, name: '소파 배치 추천' }).waitFor()
  assert.equal(await answer().locator('strong').textContent(), '창가에서 한 칸 띄우기')
  assert.equal(await answer().locator('em').textContent(), '동선 확보')
  assert.equal(await answer().locator('ol > li').count(), 2)
  assert.equal(await answer().locator('.chat-markdown ul > li').count(), 1)
  assert.equal(await answer().locator('blockquote').textContent(), '치수를 확인해 주세요.')
  assert.match(await answer().locator('pre code').first().textContent(), /const width = 2200/)
  assert.equal(
    await answer()
      .locator('.chat-markdown script, .chat-markdown img, .chat-markdown iframe')
      .count(),
    0,
  )
  assert.equal(await page.evaluate(() => window.markdownExecuted), undefined)
  const links = await answer()
    .locator('.chat-markdown a')
    .evaluateAll((links) => links.map((a) => ({ href: a.href, target: a.target, rel: a.rel })))
  assert.equal(links.length, 2)
  for (const link of links) {
    assert.match(link.href, /^https:\/\//)
    assert.equal(link.target, '_blank')
    assert.equal(link.rel, 'noopener noreferrer')
  }
  const user = root().getByRole('article', { name: '내 질문' })
  assert.equal((await user.textContent()).trim(), question)
  assert.equal(await user.locator('h2, strong').count(), 0)
}

async function checkWidth() {
  const widths = await answer()
    .locator('.chat-markdown')
    .evaluate((element) => ({
      own: element.scrollWidth <= element.clientWidth,
      panel:
        document.querySelector('#markdown-test section > div').scrollWidth <=
        document.querySelector('#markdown-test section > div').clientWidth,
    }))
  assert.deepEqual(widths, { own: true, panel: true })
  assert.equal(
    await answer()
      .locator('pre')
      .last()
      .evaluate((pre) => pre.scrollWidth > pre.clientWidth),
    true,
  )
}

try {
  await page.goto(base)
  for (const mode of ['general', 'project']) {
    await mount(mode)
    await root().getByRole('button', { name: '질문 보내기' }).waitFor()
    await root().getByRole('textbox', { name: '남이사에게 질문' }).fill(question)
    await root().getByRole('button', { name: '질문 보내기' }).click()
    await page.waitForFunction(() => Boolean(window.markdownStream))
    await event('message', { conversationId: 3, delta: parts[0] })
    await answer().getByRole('heading', { name: '소파 배치 추천' }).waitFor()
    for (const delta of parts.slice(1, 4)) await event('message', { conversationId: 3, delta })
    await answer().locator('strong').waitFor()
    assert.match(await answer().locator('pre code').textContent(), /const width = 2200/)
    if (shots) await root().screenshot({ path: `${shots}/${mode}-streaming.png` })
    for (const delta of parts.slice(4)) await event('message', { conversationId: 3, delta })
    await event('sources', { items: [source] })
    if (mode === 'project')
      await event('suggestion', { pageId: 'page-1', summary: '소파 배치 추천', moves: [] })
    assert.equal(await root().getByRole('button', { name: '미리보기', exact: true }).count(), 0)
    await event('done', { conversationId: 3, messageId: 9, inputTokens: 4, outputTokens: 20 })
    await page.evaluate(() => {
      window.markdownStream.close()
      window.markdownStream = undefined
    })
    projectSaved ||= mode === 'project'
    await root().getByRole('button', { name: '질문 보내기' }).waitFor({ state: 'visible' })
    await checkAnswer()
    await root().getByRole('link', { name: '배치 참고 문서' }).waitFor()
    if (mode === 'project') {
      await root().getByRole('button', { name: '미리보기', exact: true }).waitFor()
      await root().getByRole('button', { name: '새 페이지로 만들기', exact: true }).waitFor()
    } else {
      await page.waitForFunction(
        (raw) =>
          JSON.parse(localStorage.getItem('naisa:general-chat:v1:7'))?.[0]?.messages?.[1]
            ?.content === raw,
        raw,
      )
    }
    await checkWidth()
    if (shots) await root().screenshot({ path: `${shots}/${mode}-complete.png` })
    await page.setViewportSize({ width: 360, height: 800 })
    await checkWidth()
    if (shots) await root().screenshot({ path: `${shots}/${mode}-mobile.png` })
    await page.reload()
    await mount(mode)
    await checkAnswer()
    await checkWidth()
    if (shots) await root().screenshot({ path: `${shots}/${mode}-history.png` })
    await page.setViewportSize({ width: 900, height: 850 })
    console.log(
      `${mode}: streaming, completion, history, plain user text, security, mobile width passed`,
    )
  }
  assert.deepEqual(errors, [])
} finally {
  await browser.close()
}
