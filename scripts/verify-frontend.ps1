[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$frontendRoot = Join-Path $repoRoot 'frontend'
$npm = if ($env:OS -eq 'Windows_NT') { 'npm.cmd' } else { 'npm' }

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
    Invoke-Checked @($npm, 'ci')
    Invoke-Checked @($npm, 'run', 'lint:check')
    Invoke-Checked @($npm, 'run', 'type-check')
    Invoke-Checked @($npm, 'run', 'test')
    Invoke-Checked @($npm, 'run', 'build-only')
    Invoke-Checked @($npm, 'run', 'build-storybook')
}
finally {
    Pop-Location
}
