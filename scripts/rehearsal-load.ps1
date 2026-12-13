<#
.SYNOPSIS
  Loads a running FestPro with N waiters over HTTP(S) and measures errors and latency.
.DESCRIPTION
  Needs the festival made by rehearsal-seed.ps1 (and its credentials file). Phase 1: every waiter logs in, opens
  its own tables and sends orders, repeating one send per table with the same client uuid (duplicates must not
  appear). Phase 2, on a quiet system: single orders one second apart, timing POST to the change event that a
  cashier stream receives (criterion: under 2 seconds). Orders go to the rehearsal tables: restore the backup
  taken before the rehearsal when done.
#>
param(
    [string]$CredentialsFile = (Join-Path (Split-Path -Parent $PSScriptRoot) 'rehearsal/credentials.txt'),
    [int]$Waiters = 20,
    [int]$TablesEach = 3,
    [int]$OrdersPerTable = 2,
    [int]$Probes = 10,
    [switch]$SkipCertificateCheck
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/FestProClient.ps1"

if (-not (Test-Path -LiteralPath $CredentialsFile)) { Write-Error "Manca ${CredentialsFile}: lancia prima rehearsal-seed.ps1."; exit 1 }
$entries = Get-Content -LiteralPath $CredentialsFile -Encoding UTF8 | Where-Object { $_ -and -not $_.StartsWith('#') }
$baseUrl = ($entries | Where-Object { $_ -like 'BASE_URL=*' } | Select-Object -First 1).Substring(9)
$waiterCreds = @($entries | Where-Object { $_ -like 'WAITER *' } | ForEach-Object { $p = $_ -split ' '; @{ User = $p[1]; Secret = $p[2] } })
$cashier = ($entries | Where-Object { $_ -like 'CASHIER *' } | Select-Object -First 1) -split ' '
if ($waiterCreds.Count -lt $Waiters) { Write-Error "Nel file ci sono solo $($waiterCreds.Count) camerieri."; exit 1 }
$waiterCreds = $waiterCreds | Select-Object -First $Waiters
$skip = $SkipCertificateCheck.IsPresent

function Get-Percentile([double[]]$values, [double]$p) {
    if (@($values).Count -eq 0) { return 0 }
    $sorted = $values | Sort-Object
    return $sorted[[Math]::Min($sorted.Count - 1, [int][Math]::Ceiling($p * $sorted.Count) - 1)]
}

# Cashier stream: records the arrival time of every TABLES change.
$cashierClient = Connect-FestPro -BaseUrl $baseUrl -Username $cashier[1] -Secret $cashier[2] -Page '/cashier' -SkipCertificateCheck:$skip
$arrivals = [System.Collections.Concurrent.ConcurrentQueue[datetime]]::new()
$connected = [System.Collections.Concurrent.ConcurrentQueue[int]]::new()
$listener = Start-ThreadJob -ScriptBlock {
    $handler = [System.Net.Http.HttpClientHandler]::new()
    $handler.CookieContainer = ($using:cashierClient).Session.Cookies
    if ($using:skip) { $handler.ServerCertificateCustomValidationCallback = [System.Net.Http.HttpClientHandler]::DangerousAcceptAnyServerCertificateValidator }
    $http = [System.Net.Http.HttpClient]::new($handler)
    $http.Timeout = [TimeSpan]::FromMinutes(30)
    $request = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::Get, "$($using:baseUrl)/api/stream")
    $response = $http.SendAsync($request, [System.Net.Http.HttpCompletionOption]::ResponseHeadersRead).GetAwaiter().GetResult()
    $reader = [System.IO.StreamReader]::new($response.Content.ReadAsStreamAsync().GetAwaiter().GetResult())
    ($using:connected).Enqueue($response.StatusCode.value__)
    while ($true) {
        $line = $reader.ReadLine()
        if ($null -eq $line) { break }
        if ($line.StartsWith('data:') -and $line.Contains('"TABLES"')) { ($using:arrivals).Enqueue([datetime]::UtcNow) }
    }
}
$deadline = (Get-Date).AddSeconds(15)
while ($connected.Count -eq 0 -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 100 }
if ($connected.Count -eq 0) { Write-Error 'Il flusso della cassa non si è aperto.'; exit 1 }

Write-Host "Fase 1: $Waiters camerieri, $TablesEach tavoli ciascuno, $OrdersPerTable ordini per tavolo..."
$menu = (Invoke-FestProApi $cashierClient GET '/api/menu').Data
$products = @($menu | ForEach-Object { $_.products } | Where-Object { $_.available })
$started = Get-Date
$results = 0..($Waiters - 1) | ForEach-Object -ThrottleLimit $Waiters -Parallel {
    . "$using:PSScriptRoot/FestProClient.ps1"
    $cred = ($using:waiterCreds)[$_]
    $index = $_
    $out = [System.Collections.Generic.List[object]]::new()
    try {
        $client = Connect-FestPro -BaseUrl $using:baseUrl -Username $cred.User -Secret $cred.Secret -Page '/waiter' -SkipCertificateCheck:$using:skip
        $tables = @((Invoke-FestProApi $client GET '/api/tables').Data)
        $mine = $tables | Select-Object -Skip ($index * $using:TablesEach) -First $using:TablesEach
        foreach ($table in $mine) {
            # A table left open by an earlier run keeps its bill: send the orders there (restore the backup for a clean start).
            $opened = Invoke-FestProApi $client POST "/api/tables/$($table.id)/bill" @{ covers = 4 } -AllowError
            $bill = if ($opened.Status -eq 201) { $opened.Data } elseif ($table.billId) { [pscustomobject]@{ id = $table.billId } } else { throw "Tavolo $($table.number): $($opened.Status)" }
            for ($o = 0; $o -lt $using:OrdersPerTable; $o++) {
                $lines = @(($using:products | Get-Random -Count 3) | ForEach-Object { @{ productId = $_.id; qty = 2; note = $null } })
                $body = @{ clientUuid = [guid]::NewGuid().ToString(); lines = $lines }
                $sw = [Diagnostics.Stopwatch]::StartNew()
                $first = Invoke-FestProApi $client POST "/api/bills/$($bill.id)/orders" $body -AllowError
                $sw.Stop()
                $out.Add([pscustomobject]@{ Kind = 'order'; Ms = $sw.Elapsed.TotalMilliseconds; Status = $first.Status })
                if ($o -eq 0) {
                    $again = Invoke-FestProApi $client POST "/api/bills/$($bill.id)/orders" $body -AllowError
                    $out.Add([pscustomobject]@{ Kind = 'repeat'; Ms = 0; Status = $again.Status })
                }
            }
        }
    } catch {
        $out.Add([pscustomobject]@{ Kind = 'error'; Ms = 0; Status = $_.Exception.Message })
    }
    $out
}
$elapsed = ((Get-Date) - $started).TotalSeconds
$orders = @($results | Where-Object { $_.Kind -eq 'order' })
$repeats = @($results | Where-Object { $_.Kind -eq 'repeat' })
$errors = @($results | Where-Object { $_.Kind -eq 'error' }) + @($orders | Where-Object { $_.Status -ne 201 }) + @($repeats | Where-Object { $_.Status -ne 200 })
$ms = [double[]]@($orders | ForEach-Object { $_.Ms })

Write-Host "Fase 2: $Probes ordini singoli a sistema fermo..."
$probeClient = Connect-FestPro -BaseUrl $baseUrl -Username $waiterCreds[0].User -Secret $waiterCreds[0].Secret -Page '/waiter' -SkipCertificateCheck:$skip
# Waiter 1's first table already has an open bill from phase 1: reuse it, so the probe needs no free table.
$probeTable = @((Invoke-FestProApi $probeClient GET '/api/tables').Data | Where-Object { $_.billId }) | Select-Object -First 1
$probeMs = @()
if ($probeTable) {
    $probeBill = [pscustomobject]@{ id = $probeTable.billId }
    Start-Sleep -Seconds 1
    for ($i = 0; $i -lt $Probes; $i++) {
        $drain = [datetime]::MinValue; while ($arrivals.TryDequeue([ref]$drain)) { }
        $sent = [datetime]::UtcNow
        $null = Invoke-FestProApi $probeClient POST "/api/bills/$($probeBill.id)/orders" @{
            clientUuid = [guid]::NewGuid().ToString(); lines = @(@{ productId = $products[0].id; qty = 1; note = $null }) }
        $limit = (Get-Date).AddSeconds(5); $arrival = [datetime]::MinValue
        while (-not $arrivals.TryPeek([ref]$arrival) -and (Get-Date) -lt $limit) { Start-Sleep -Milliseconds 5 }
        $probeMs += if ($arrival -gt [datetime]::MinValue) { ($arrival - $sent).TotalMilliseconds } else { 5000 }
        Start-Sleep -Seconds 1
    }
}
Stop-Job $listener -ErrorAction SilentlyContinue; Remove-Job $listener -Force -ErrorAction SilentlyContinue

'{0,-34}{1}' -f 'Ordini inviati (fase 1):', $orders.Count
'{0,-34}{1}' -f 'Errori o doppioni:', $errors.Count
'{0,-34}{1:N1} s' -f 'Durata fase 1:', $elapsed
'{0,-34}{1:N0} / {2:N0} / {3:N0} ms' -f 'Invio ordine p50 / p95 / max:', (Get-Percentile $ms 0.5), (Get-Percentile $ms 0.95), (Get-Percentile $ms 1)
if ($probeMs.Count -gt 0) {
    '{0,-34}{1:N0} / {2:N0} / {3:N0} ms' -f 'Ordine -> cassa p50 / p95 / max:', (Get-Percentile $probeMs 0.5), (Get-Percentile $probeMs 0.95), (Get-Percentile $probeMs 1)
}
$errors | Select-Object -First 5 | ForEach-Object { "  errore: $($_.Kind) $($_.Status)" }
$slow = $probeMs.Count -eq 0 -or (Get-Percentile $probeMs 1) -ge 2000
if ($errors.Count -gt 0 -or $slow) { Write-Host 'ESITO: NON SUPERATO'; exit 1 }
Write-Host 'ESITO: superato (nessun errore, ordine in cassa sotto i 2 secondi)'
