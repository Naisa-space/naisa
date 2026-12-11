// 의존성 설치 시간과 node_modules 크기를 잰다.
// node tools/measure/install.mjs <frontend 폴더> <반복 횟수> -- <설치 명령...>
// 매번 node_modules를 지우고 설치하므로 측정용 복사본에서 실행한다.
import { spawnSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'

const [dir, runs, , command, ...args] = process.argv.slice(2)

function measure(folder) {
  let files = 0
  let bytes = 0
  const walk = (current) => {
    for (const entry of fs.readdirSync(current, { withFileTypes: true })) {
      const file = path.join(current, entry.name)
      if (entry.isSymbolicLink()) continue
      if (entry.isDirectory()) walk(file)
      else {
        files += 1
        bytes += fs.statSync(file).size
      }
    }
  }
  walk(folder)
  return { files, mb: Number((bytes / 1048576).toFixed(1)) }
}

const times = []
for (let run = 0; run < Number(runs); run += 1) {
  for (const folder of ['node_modules', 'packages/ui/node_modules']) {
    fs.rmSync(path.join(dir, folder), { recursive: true, force: true })
  }
  const start = performance.now()
  const result = spawnSync(command, args, {
    cwd: dir,
    shell: true,
    stdio: 'ignore',
    env: { ...process.env, CI: 'true' },
  })
  const seconds = (performance.now() - start) / 1000
  if (result.status !== 0) throw new Error(`설치 실패: ${result.status}`)
  times.push(Number(seconds.toFixed(1)))
  console.log(`${run + 1}회: ${seconds.toFixed(1)}초`)
}
const sorted = [...times].sort((a, b) => a - b)
const middle = Math.floor(sorted.length / 2)
const median =
  sorted.length % 2 === 1
    ? sorted[middle]
    : Number(((sorted[middle - 1] + sorted[middle]) / 2).toFixed(1))
console.log(JSON.stringify({ times, median, ...measure(path.join(dir, 'node_modules')) }))
