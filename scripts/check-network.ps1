<#
.SYNOPSIS
  Checks that FestPro is reachable the way the phones will reach it.
.DESCRIPTION
  Prints this PC's IPv4 addresses, whether the port answers, the HTTPS certificate (subject, expiry) read from the
  handshake, the answer of /login, and whether Windows Firewall has an inbound rule for the port.
  Run it on the cash PC with the app started; then open the printed address from a phone on the same Wi-Fi.
#>
param(
    [int]$Port = 443,
    [string]$HostName = 'localhost'
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Continue'
$problems = 0

function Write-Check([bool]$ok, [string]$text) {
    if (-not $ok) { $script:problems++ }
    Write-Host ('{0} {1}' -f $(if ($ok) { '[ok]' } else { '[!!]' }), $text)
}

$addresses = @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } | Select-Object -ExpandProperty IPAddress)
Write-Check ($addresses.Count -gt 0) ("Indirizzi di questo PC: " + ($addresses -join ', '))
if ($addresses.Count -gt 0) { Write-Host "     Dal telefono: https://$($addresses[0]):$Port/ (usa il nome del certificato, se ce l'hai)" }

$open = $false
try {
    $probe = [Net.Sockets.TcpClient]::new()
    $open = $probe.ConnectAsync($HostName, $Port).Wait(3000) -and $probe.Connected
    $probe.Dispose()
} catch { $open = $false }
Write-Check $open "La porta $Port risponde su $HostName"

if ($open) {
    try {
        $client = [Net.Sockets.TcpClient]::new($HostName, $Port)
        $ssl = [Net.Security.SslStream]::new($client.GetStream(), $false, { $true })
        $ssl.AuthenticateAsClient($HostName)
        $cert = [Security.Cryptography.X509Certificates.X509Certificate2]::new($ssl.RemoteCertificate)
        $days = [int]($cert.NotAfter - (Get-Date)).TotalDays
        Write-Check ($days -gt 14) "Certificato: $($cert.Subject), scade il $($cert.NotAfter.ToString('yyyy-MM-dd')) (tra $days giorni)"
        Write-Check ($cert.Issuer -ne $cert.Subject) "Certificato firmato da un'autorità (non autofirmato): i telefoni non mostreranno avvisi"
        $ssl.Dispose(); $client.Dispose()
    } catch {
        Write-Check $false "Handshake HTTPS non riuscito: $($_.Exception.Message)"
    }
    try {
        $r = Invoke-WebRequest -Uri "https://${HostName}:$Port/login" -SkipCertificateCheck -SkipHttpErrorCheck -TimeoutSec 10
        Write-Check ($r.StatusCode -eq 200) "/login risponde $($r.StatusCode)"
    } catch {
        Write-Check $false "/login non raggiungibile: $($_.Exception.Message)"
    }
}

$ruleCount = 0
try {
    $filters = @(Get-NetFirewallPortFilter -ErrorAction Stop | Where-Object { $_.Protocol -eq 'TCP' -and $_.LocalPort -contains "$Port" })
    $enabled = @(Get-NetFirewallRule -Direction Inbound -Enabled True -Action Allow -ErrorAction Stop | Select-Object -ExpandProperty InstanceID)
    $ruleCount = @($filters | Where-Object { $enabled -contains $_.InstanceID }).Count
} catch { $ruleCount = -1 }
if ($ruleCount -lt 0) {
    Write-Host '[??] Firewall: non leggibile da questo account. Riprova da PowerShell come amministratore.'
} else {
    Write-Check ($ruleCount -gt 0) "Firewall: regola in ingresso per la porta $Port (se manca, i telefoni non arrivano)"
}

if ($problems -gt 0) { Write-Host "$problems controlli da guardare."; exit 1 }
Write-Host 'Tutto a posto.'
