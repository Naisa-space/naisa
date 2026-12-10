// 장식용 3D 이미지를 다시 만든다: npm run assets -- [이름 일부]
import { mkdir, writeFile } from 'node:fs/promises'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

import { chromium } from 'playwright'
import { createServer } from 'vite'

const root = fileURLToPath(new URL('../..', import.meta.url))
const commonAssets = resolve(root, 'packages/ui/src/assets')
const workspaceAssets = resolve(root, 'src/entities/workspace/assets')
const filter = process.argv[2] ?? ''

const server = await createServer({ root, server: { port: 5199 }, logLevel: 'error' })
await server.listen()
const browser = await chromium.launch({ channel: 'chrome' })
try {
  const page = await browser.newPage()
  page.on('pageerror', (error) => console.error(error))
  await page.goto(`${server.resolvedUrls.local[0]}tools/assets/index.html`)
  await page.waitForFunction(() => window.assetNames, undefined, { timeout: 60_000 })
  const names = await page.evaluate(() => window.assetNames)
  for (const name of names.filter((item) => item.includes(filter))) {
    const url = await page.evaluate((item) => window.renderAsset(item), name)
    const file = resolve(
      name.startsWith('furniture/') ? workspaceAssets : commonAssets,
      `${name}.webp`,
    )
    await mkdir(dirname(file), { recursive: true })
    await writeFile(file, Buffer.from(url.split(',')[1], 'base64'))
    console.log(`${name}.webp`)
  }
} finally {
  await browser.close()
  await server.close()
}
