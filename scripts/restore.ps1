<#
.SYNOPSIS
  Restores a dump made by backup.ps1 into the FestPro database.
.DESCRIPTION
  Replaces the tables of the database with those of the dump. Stop the application first.
  -File   the .sql.gz file to restore.
  -Force  does not ask for confirmation.
#>
param(
    [Parameter(Mandatory = $true)][string]$File,
    [switch]$Force
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not (Test-Path -LiteralPath $File)) {
    Write-Error "File non trovato: $File"
    exit 1
}
$item = Get-Item -LiteralPath $File
if ($item.Length -le 0) {
    Write-Error "Il file è vuoto: $File"
    exit 1
}

Write-Host "Sto per sostituire i dati del database con quelli di $($item.Name) ($($item.LastWriteTime))."
Write-Host 'L''app deve essere ferma. I dati attuali andranno persi.'
if (-not $Force) {
    $answer = Read-Host 'Scrivi SI per continuare'
    if ($answer -ne 'SI') {
        Write-Host 'Ripristino annullato.'
        exit 1
    }
}

docker compose cp $item.FullName db:/tmp/festpro-restore.sql.gz
if ($LASTEXITCODE -ne 0) { Write-Error 'Non riesco a copiare il file nel database.'; exit 1 }
try {
    docker compose exec -T db sh -c 'gzip -t /tmp/festpro-restore.sql.gz && gunzip -c /tmp/festpro-restore.sql.gz | mysql -u festpro -p"$MYSQL_PASSWORD" festpro'
    if ($LASTEXITCODE -ne 0) { Write-Error 'Il ripristino non è riuscito.'; exit 1 }
} finally {
    docker compose exec -T db rm -f /tmp/festpro-restore.sql.gz 2>$null | Out-Null
}
Write-Host 'Ripristino completato. Ora puoi riavviare l''app.'
