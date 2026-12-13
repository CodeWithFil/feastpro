<#
.SYNOPSIS
  Starts FestPro in production: the database in Docker, then the application as a jar with the prod profile.
.DESCRIPTION
  Reads .env (and the environment) for the database password, the HTTPS certificate and its password.
  -NoDatabase  does not start the database (it is already running).
  -DryRun      only checks and prints what it would do.
#>
param(
    [switch]$NoDatabase,
    [switch]$DryRun
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Stop-WithMessage([string]$message) {
    Write-Error $message
    exit 1
}

function Read-DotEnv([string]$path) {
    $values = @{}
    foreach ($line in Get-Content -LiteralPath $path -Encoding UTF8) {
        $text = $line.Trim()
        if ($text -eq '' -or $text.StartsWith('#') -or -not $text.Contains('=')) { continue }
        $index = $text.IndexOf('=')
        $values[$text.Substring(0, $index).Trim()] = $text.Substring($index + 1).Trim()
    }
    return $values
}

function Get-Setting([hashtable]$fromFile, [string]$name) {
    $fromEnvironment = [Environment]::GetEnvironmentVariable($name)
    if ($fromEnvironment) { return $fromEnvironment }
    if ($fromFile.ContainsKey($name)) { return $fromFile[$name] }
    return ''
}

if (-not (Test-Path -LiteralPath '.env')) {
    Stop-WithMessage 'Manca il file .env. Copia .env.example in .env e scrivi i valori.'
}
$settings = Read-DotEnv '.env'

if (-not (Get-Setting $settings 'FESTPRO_DB_PASSWORD')) {
    Stop-WithMessage 'In .env manca FESTPRO_DB_PASSWORD, la password del database.'
}
$keystore = Get-Setting $settings 'FESTPRO_SSL_KEYSTORE'
if (-not $keystore) {
    Stop-WithMessage 'In .env manca FESTPRO_SSL_KEYSTORE, il percorso del certificato HTTPS (file .p12). Senza HTTPS l''app non parte.'
}
if (-not (Test-Path -LiteralPath $keystore)) {
    Stop-WithMessage "Il certificato HTTPS non si trova: $keystore. Controlla FESTPRO_SSL_KEYSTORE in .env."
}
if (-not (Get-Setting $settings 'FESTPRO_SSL_KEYSTORE_PASSWORD')) {
    Stop-WithMessage 'In .env manca FESTPRO_SSL_KEYSTORE_PASSWORD, la password del certificato.'
}

$jar = Get-ChildItem -Path 'target' -Filter 'festpro-*.jar' -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -notlike '*.original' } | Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $jar) {
    Stop-WithMessage 'Manca il jar dell''app. Costruiscilo con: ./mvnw package -DskipTests'
}

if ($DryRun) {
    if (-not $NoDatabase) { Write-Host 'docker compose up -d --wait db' }
    Write-Host "java -jar $($jar.FullName) --spring.profiles.active=prod"
    exit 0
}

if (-not $NoDatabase) {
    docker compose up -d --wait db
    if ($LASTEXITCODE -ne 0) { Stop-WithMessage 'Il database non è partito. Controlla che Docker sia acceso.' }
}

Write-Host "Avvio di FestPro ($($jar.Name)). Per fermarlo premi Ctrl+C."
java -jar $jar.FullName --spring.profiles.active=prod
exit $LASTEXITCODE
