<#
.SYNOPSIS
  Builds the release package: dist/festpro-<version>.zip.
.DESCRIPTION
  Runs the tests (unless -SkipTests), builds the jar and gathers everything an installer needs: the jar,
  the Dockerfile and both compose files, the scripts, .env.example, the manual and the deployment guide.
  Nothing from the machine that builds it goes in: no .env, no certificates, no backups, no logs.
#>
param(
    [switch]$SkipTests
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Stop-WithMessage([string]$text) {
    Write-Host $text -ForegroundColor Red
    exit 1
}

$pom = Get-Content -LiteralPath 'pom.xml' -Raw -Encoding UTF8
if ($pom -notmatch '<artifactId>festpro</artifactId>\s*<version>([^<]+)</version>') {
    Stop-WithMessage 'Non trovo la versione in pom.xml.'
}
$version = $Matches[1]
if ($version -like '*SNAPSHOT*') {
    Stop-WithMessage "La versione $version non è una release."
}

$goal = if ($SkipTests) { 'package -DskipTests' } else { 'verify' }
Write-Host "Costruisco FestPro $version ($goal)..."
& ./mvnw -B -q $goal.Split(' ')
if ($LASTEXITCODE -ne 0) { Stop-WithMessage 'La build non è riuscita.' }

$jar = Get-ChildItem -Path 'target' -Filter "festpro-$version.jar" | Select-Object -First 1
if (-not $jar) { Stop-WithMessage "Manca target/festpro-$version.jar." }

$name = "festpro-$version"
$stage = Join-Path 'dist' $name
if (Test-Path -LiteralPath 'dist') { Remove-Item -LiteralPath 'dist' -Recurse -Force }
New-Item -ItemType Directory -Path $stage, "$stage/scripts", "$stage/docs" | Out-Null

Copy-Item -LiteralPath $jar.FullName -Destination "$stage/festpro.jar"
Copy-Item -LiteralPath 'deploy/Dockerfile', 'compose.yaml', 'compose.hosted.yaml', '.env.example' -Destination $stage
Copy-Item -Path 'scripts/*' -Exclude 'rehearsal-*', 'package.ps1' -Destination "$stage/scripts" -Recurse
Copy-Item -LiteralPath 'docs/manual' -Destination "$stage/docs/manual" -Recurse
Copy-Item -LiteralPath 'docs/DEPLOY.md', 'docs/REHEARSAL.md' -Destination "$stage/docs"
Copy-Item -LiteralPath 'THIRD_PARTY_NOTICES.md' -Destination $stage
Set-Content -LiteralPath "$stage/VERSION" -Value $version -Encoding ascii

$zip = Join-Path 'dist' "$name.zip"
Compress-Archive -Path $stage -DestinationPath $zip
$hash = (Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash.ToLower()
Set-Content -LiteralPath "$zip.sha256" -Value "$hash  $name.zip" -Encoding ascii
Write-Host "Pronto: $zip"
Write-Host "SHA-256: $hash"
