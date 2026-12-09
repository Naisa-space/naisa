[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'

& (Join-Path $PSScriptRoot 'verify-frontend.ps1')
& (Join-Path $PSScriptRoot 'verify-backend.ps1')

Write-Host 'Frontend and backend verification completed.'
