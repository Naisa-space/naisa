[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$frontendRoot = Join-Path $repoRoot 'frontend'
# pnpm.ps1은 실행 정책에 막힐 수 있어 pnpm.cmd·pnpm.exe 같은 실행 파일만 고른다.
$pnpm = Get-Command pnpm -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $pnpm) {
    throw 'pnpm을 찾지 못했습니다. corepack enable pnpm 또는 npm install -g pnpm으로 설치하세요.'
}
$pnpm = $pnpm.Source

function Invoke-Checked {
    param([Parameter(Mandatory)][string[]]$Command)

    $executable = $Command[0]
    $arguments = @($Command | Select-Object -Skip 1)
    & $executable @arguments
    if ($LASTEXITCODE -ne 0) {
        throw "Command failed ($LASTEXITCODE): $($Command -join ' ')"
    }
}

Push-Location $frontendRoot
try {
    Invoke-Checked @($pnpm, 'install', '--frozen-lockfile')
    Invoke-Checked @($pnpm, 'run', 'lint:check')
    Invoke-Checked @($pnpm, 'run', 'type-check')
    Invoke-Checked @($pnpm, 'run', 'test')
    Invoke-Checked @($pnpm, 'run', 'build-only')
    Invoke-Checked @($pnpm, 'run', 'build-storybook')
}
finally {
    Pop-Location
}
