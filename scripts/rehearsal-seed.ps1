<#
.SYNOPSIS
  Prepares a "Prova generale" festival with tables, menu and test users for the rehearsal.
.DESCRIPTION
  Logs in as an administrator (the password is read as a hidden prompt, or from FESTPRO_ADMIN_SECRET) and creates:
  one zone, 60 tables, a small menu (one product unavailable), N waiters with random 6-digit PINs, one cashier and
  the two stations. The credentials go to rehearsal/credentials.txt, which Git ignores.
  The rehearsal festival becomes the active one when it is the first festival; otherwise the script stops unless
  -BackupDone is given, because it then activates it. Take a backup first (scripts/backup.ps1) and restore after.
#>
param(
    [string]$BaseUrl = 'https://localhost',
    [string]$AdminUser = 'admin',
    [int]$Waiters = 20,
    [switch]$BackupDone,
    [switch]$SkipCertificateCheck,
    [string]$CredentialsFile = (Join-Path (Split-Path -Parent $PSScriptRoot) 'rehearsal/credentials.txt')
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/FestProClient.ps1"

$secret = [Environment]::GetEnvironmentVariable('FESTPRO_ADMIN_SECRET')
if (-not $secret) {
    $secure = Read-Host -AsSecureString "Password di $AdminUser"
    $secret = [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
}
$admin = Connect-FestPro -BaseUrl $BaseUrl -Username $AdminUser -Secret $secret -Page '/admin/festival' -SkipCertificateCheck:$SkipCertificateCheck
$secret = $null

$existing = (Invoke-FestProApi $admin GET '/api/admin/festivals').Data
if (@($existing).Count -gt 0 -and -not $BackupDone) {
    Write-Error 'Esiste già un festival. Fai prima un backup (scripts/backup.ps1) e rilancia con -BackupDone: la prova attiverà il festival di prova.'
    exit 1
}

$festival = (Invoke-FestProApi $admin POST '/api/admin/festivals' @{
        name = 'Prova generale'; startsOn = (Get-Date).ToString('yyyy-MM-dd'); endsOn = (Get-Date).AddDays(1).ToString('yyyy-MM-dd')
        coverCents = 200; billHeader = 'Prova generale'; paperFormat = 'ROLL_80' }).Data
$null = Invoke-FestProApi $admin POST "/api/admin/festivals/$($festival.id)/activate" -AllowError
$area = (Invoke-FestProApi $admin POST "/api/admin/festivals/$($festival.id)/areas" @{ name = 'Sala' }).Data
$null = Invoke-FestProApi $admin POST "/api/admin/festivals/$($festival.id)/tables/bulk" @{ from = 1; to = 60; areaId = $area.id; seats = 6 }

$food = (Invoke-FestProApi $admin POST "/api/admin/festivals/$($festival.id)/categories" @{ name = 'Piatti' }).Data
$drinks = (Invoke-FestProApi $admin POST "/api/admin/festivals/$($festival.id)/categories" @{ name = 'Bevande' }).Data
$products = @(
    @($food.id, 'Gnocchi al ragù', 850, 'KITCHEN', $true), @($food.id, 'Tagliatelle', 800, 'KITCHEN', $true),
    @($food.id, 'Salsicce alla brace', 900, 'KITCHEN', $true), @($food.id, 'Tiramisù', 450, 'KITCHEN', $false),
    @($drinks.id, 'Acqua', 100, 'BAR', $true), @($drinks.id, 'Vino rosso', 350, 'BAR', $true),
    @($drinks.id, 'Birra media', 500, 'BAR', $true), @($drinks.id, 'Caffè', 120, 'BAR', $true))
foreach ($p in $products) {
    $null = Invoke-FestProApi $admin POST "/api/admin/categories/$($p[0])/products" @{
        name = $p[1]; priceCents = $p[2]; department = $p[3]; available = $p[4] }
}

$lines = @("# Credenziali di prova, generate $(Get-Date -Format 'yyyy-MM-dd HH:mm'). Non committare.", "BASE_URL=$BaseUrl")
for ($i = 1; $i -le $Waiters; $i++) {
    $name = 'prova.cameriere{0:d2}' -f $i; $pin = New-RandomSecret 6
    $null = Invoke-FestProApi $admin POST '/api/admin/users' @{ username = $name; secret = $pin; role = 'WAITER'; department = $null }
    $lines += "WAITER $name $pin"
}
$cashierPw = New-RandomSecret
$null = Invoke-FestProApi $admin POST '/api/admin/users' @{ username = 'prova.cassa'; secret = $cashierPw; role = 'CASHIER'; department = $null }
$lines += "CASHIER prova.cassa $cashierPw"
foreach ($d in 'KITCHEN', 'BAR') {
    $name = "prova.$($d.ToLower())"; $pw = New-RandomSecret
    $null = Invoke-FestProApi $admin POST '/api/admin/users' @{ username = $name; secret = $pw; role = 'STATION'; department = $d }
    $lines += "STATION $name $pw"
}
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $CredentialsFile) | Out-Null
Set-Content -LiteralPath $CredentialsFile -Value $lines -Encoding UTF8
Write-Host "Festival di prova pronto: 60 tavoli, 8 prodotti, $Waiters camerieri, 1 cassa, 2 postazioni."
Write-Host "Credenziali in $CredentialsFile (file ignorato da Git)."
