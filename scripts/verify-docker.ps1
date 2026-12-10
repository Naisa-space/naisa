[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$projectName = 'naisa-verify'

function Invoke-DockerCompose {
    param([Parameter(Mandatory)][string[]]$Arguments)

    & docker compose --project-name $projectName @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "docker compose failed ($LASTEXITCODE): $($Arguments -join ' ')"
    }
}

Push-Location $repoRoot
try {
    & docker info *> $null
    if ($LASTEXITCODE -ne 0) {
        throw 'Docker daemon is not running.'
    }

    Invoke-DockerCompose @('build', '--pull')
    Invoke-DockerCompose @('up', '--detach', '--wait')

    $frontend = Invoke-WebRequest -UseBasicParsing 'http://localhost:5173/'
    $backend = Invoke-WebRequest -UseBasicParsing 'http://localhost:8080/v3/api-docs'
    $swagger = Invoke-WebRequest -UseBasicParsing 'http://localhost:8080/swagger-ui.html'

    if ($frontend.StatusCode -ne 200 -or $backend.StatusCode -ne 200 -or $swagger.StatusCode -ne 200) {
        throw "Unexpected HTTP status: frontend=$($frontend.StatusCode), backend=$($backend.StatusCode), swagger=$($swagger.StatusCode)"
    }

    Write-Host "Docker verification passed: frontend=$($frontend.StatusCode), backend=$($backend.StatusCode), swagger=$($swagger.StatusCode)"
}
catch {
    # 컨테이너를 지우기 전에 원인을 남긴다.
    & docker compose --project-name $projectName logs --no-color --tail 100
    throw
}
finally {
    & docker compose --project-name $projectName down --volumes --remove-orphans
    Pop-Location
}
