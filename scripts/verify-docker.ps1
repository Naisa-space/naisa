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
	if ([string]::IsNullOrWhiteSpace($env:JWT_SECRET)) {
		$bytes = [byte[]]::new(32)
		$generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
		try {
			$generator.GetBytes($bytes)
		}
		finally {
			$generator.Dispose()
		}
		$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
	}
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

    # nginx가 평면도 이미지(최대 10MB)를 기본 상한(1MB)에서 막지 않고 백엔드로 넘기는지 확인한다.
    # 로그인하지 않았으므로 백엔드까지 가면 401 또는 403이고, nginx가 막으면 413이다.
    $uploadUrl = 'http://localhost:5173/api/projects/1/floor-plan-images/00000000-0000-0000-0000-000000000000'
    $upload = try {
        Invoke-WebRequest -UseBasicParsing -Method Put -ContentType 'image/png' -Body ([byte[]]::new(2MB)) $uploadUrl
    }
    catch {
        $_.Exception.Response
    }
    $uploadStatus = [int]$upload.StatusCode
    if ($uploadStatus -notin 401, 403) {
        throw "Floor plan upload through nginx returned $uploadStatus (413 means nginx body limit is too small)"
    }

    Write-Host "Docker verification passed: frontend=$($frontend.StatusCode), backend=$($backend.StatusCode), swagger=$($swagger.StatusCode), upload=$uploadStatus"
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
