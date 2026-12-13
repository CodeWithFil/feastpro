<#
.SYNOPSIS
  Takes a compressed dump of the FestPro database and keeps the recent ones.
.DESCRIPTION
  The dump runs inside the database container, so the password never appears on the command line of this
  computer. The file is written under a temporary name and renamed only when it is complete.
  Folder: FESTPRO_BACKUP_DIR (environment or .env), "backups" by default.
  Kept: the newest 96 files (a day at one every 15 minutes) and the newest file of each of the last 30 days.
#>
param(
    [int]$KeepRecent = 96,
    [int]$KeepDays = 30
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Get-BackupDirectory {
    $name = [Environment]::GetEnvironmentVariable('FESTPRO_BACKUP_DIR')
    if (-not $name -and (Test-Path -LiteralPath '.env')) {
        $line = Get-Content -LiteralPath '.env' -Encoding UTF8 | Where-Object { $_ -match '^\s*FESTPRO_BACKUP_DIR\s*=' } | Select-Object -First 1
        if ($line) { $name = ($line -split '=', 2)[1].Trim() }
    }
    if (-not $name) { $name = 'backups' }
    return $name
}

function Remove-OldBackups([string]$directory) {
    $files = Get-ChildItem -LiteralPath $directory -Filter 'festpro-*.sql.gz' | Sort-Object Name -Descending
    $keep = @{}
    $files | Select-Object -First $KeepRecent | ForEach-Object { $keep[$_.FullName] = $true }
    $limit = (Get-Date).Date.AddDays(-$KeepDays)
    $perDay = @{}
    foreach ($file in $files) {
        if ($file.LastWriteTime -lt $limit) { continue }
        $day = $file.LastWriteTime.ToString('yyyyMMdd')
        if (-not $perDay.ContainsKey($day)) {
            $perDay[$day] = $true
            $keep[$file.FullName] = $true
        }
    }
    foreach ($file in $files) {
        if (-not $keep.ContainsKey($file.FullName)) { Remove-Item -LiteralPath $file.FullName -Force }
    }
}

$directory = Get-BackupDirectory
New-Item -ItemType Directory -Force -Path $directory | Out-Null
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$final = Join-Path $directory "festpro-$stamp.sql.gz"
$temporary = "$final.tmp"

try {
    # pipefail: a failing mysqldump must fail the whole command, not be hidden by gzip's exit status.
    docker compose exec -T db sh -c 'set -o pipefail; mysqldump -u festpro -p"$MYSQL_PASSWORD" --single-transaction --no-tablespaces --routines festpro | gzip -c > /tmp/festpro.sql.gz && gzip -t /tmp/festpro.sql.gz && gunzip -c /tmp/festpro.sql.gz | tail -n 1 | grep -q "Dump completed"'
    if ($LASTEXITCODE -ne 0) { throw 'The dump failed. Is the database running?' }
    docker compose cp db:/tmp/festpro.sql.gz $temporary
    if ($LASTEXITCODE -ne 0) { throw 'Could not copy the dump out of the container.' }
    if (-not (Test-Path -LiteralPath $temporary) -or (Get-Item -LiteralPath $temporary).Length -le 0) {
        throw 'The dump is empty.'
    }
    Move-Item -LiteralPath $temporary -Destination $final
    Remove-OldBackups $directory
    Write-Host "Backup completato: $final ($((Get-Item -LiteralPath $final).Length) byte)"
} catch {
    if (Test-Path -LiteralPath $temporary) { Remove-Item -LiteralPath $temporary -Force }
    Write-Error "Backup non riuscito: $($_.Exception.Message)"
    exit 1
} finally {
    docker compose exec -T db rm -f /tmp/festpro.sql.gz 2>$null | Out-Null
}
