# Shared helpers for the rehearsal scripts. Dot-source it: . "$PSScriptRoot/FestProClient.ps1"

function Get-HiddenValue([string]$html, [string]$pattern) {
    $m = [regex]::Match($html, $pattern)
    if (-not $m.Success) { throw "Token non trovato nella pagina." }
    return $m.Groups[1].Value
}

function Connect-FestPro {
    <# Logs in and returns an object with the session, the CSRF token for API calls and the options. #>
    param(
        [Parameter(Mandatory)][string]$BaseUrl,
        [Parameter(Mandatory)][string]$Username,
        [Parameter(Mandatory)][string]$Secret,
        [string]$Page = '/waiter',
        [switch]$SkipCertificateCheck
    )
    $common = @{ SkipCertificateCheck = $SkipCertificateCheck.IsPresent; SkipHttpErrorCheck = $true }
    $login = Invoke-WebRequest -Uri "$BaseUrl/login" -SessionVariable session @common
    $csrf = Get-HiddenValue $login.Content 'name="_csrf"[^>]*value="([^"]+)"'
    $form = @{ username = $Username; password = $Secret; _csrf = $csrf }
    $null = Invoke-WebRequest -Uri "$BaseUrl/login" -Method Post -Body $form -WebSession $session -MaximumRedirection 5 @common
    $landing = Invoke-WebRequest -Uri "$BaseUrl$Page" -WebSession $session @common
    if ($landing.StatusCode -ne 200) { throw "Accesso non riuscito per $Username (pagina ${Page}: $($landing.StatusCode))." }
    $token = Get-HiddenValue $landing.Content 'name="_csrf" content="([^"]+)"'
    return [pscustomobject]@{ BaseUrl = $BaseUrl; Session = $session; Csrf = $token; Skip = $SkipCertificateCheck.IsPresent }
}

function Invoke-FestProApi {
    param(
        [Parameter(Mandatory)]$Client,
        [Parameter(Mandatory)][string]$Method,
        [Parameter(Mandatory)][string]$Path,
        $Body = $null,
        [switch]$AllowError
    )
    $args = @{
        Uri = "$($Client.BaseUrl)$Path"; Method = $Method; WebSession = $Client.Session
        Headers = @{ 'X-CSRF-TOKEN' = $Client.Csrf }; SkipCertificateCheck = $Client.Skip; SkipHttpErrorCheck = $true
    }
    if ($null -ne $Body) { $args.Body = ($Body | ConvertTo-Json -Depth 8 -Compress); $args.ContentType = 'application/json' }
    $response = Invoke-WebRequest @args
    $data = if ($response.Content) { $response.Content | ConvertFrom-Json } else { $null }
    if (-not $AllowError -and $response.StatusCode -ge 400) {
        throw "$Method $Path ha risposto $($response.StatusCode): $($response.Content)"
    }
    return [pscustomobject]@{ Status = [int]$response.StatusCode; Data = $data }
}

function New-RandomSecret([int]$Digits = 0) {
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $bytes = New-Object byte[] 8
    if ($Digits -gt 0) {
        $text = ''
        while ($text.Length -lt $Digits) { $rng.GetBytes($bytes); $text += ([uint64][BitConverter]::ToUInt64($bytes, 0)).ToString() }
        return $text.Substring(0, $Digits)
    }
    $alphabet = 'abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789'
    $chars = 1..16 | ForEach-Object { $rng.GetBytes($bytes); $alphabet[[int]($bytes[0] % $alphabet.Length)] }
    return -join $chars
}
