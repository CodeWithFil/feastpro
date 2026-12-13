<#
.SYNOPSIS
  Registers a Windows scheduled task that runs backup.ps1 every 15 minutes, or removes it.
.DESCRIPTION
  The task runs with your account, only while you are signed in, and stores no password.
  -DryRun      prints what it would register.
  -Unregister  removes the task.
#>
param(
    [switch]$DryRun,
    [switch]$Unregister,
    [int]$EveryMinutes = 15
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$taskName = 'FestPro backup'
$script = Join-Path $PSScriptRoot 'backup.ps1'
$pwsh = (Get-Command pwsh -ErrorAction SilentlyContinue)
$shell = if ($pwsh) { $pwsh.Source } else { (Get-Command powershell).Source }
$arguments = "-NoProfile -ExecutionPolicy Bypass -File `"$script`""

if ($Unregister) {
    if ($DryRun) { Write-Host "Toglierei il task '$taskName'."; exit 0 }
    Unregister-ScheduledTask -TaskName $taskName -Confirm:$false
    Write-Host "Task '$taskName' tolto."
    exit 0
}

if ($DryRun) {
    Write-Host "Registrerei il task '$taskName': $shell $arguments"
    Write-Host "Ogni $EveryMinutes minuti, da adesso, con il tuo account (nessuna password salvata)."
    exit 0
}

$action = New-ScheduledTaskAction -Execute $shell -Argument $arguments -WorkingDirectory (Split-Path -Parent $PSScriptRoot)
$trigger = New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Minutes $EveryMinutes)
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -MultipleInstances IgnoreNew -ExecutionTimeLimit (New-TimeSpan -Minutes 10)
$principal = New-ScheduledTaskPrincipal -UserId ([Security.Principal.WindowsIdentity]::GetCurrent().Name) -LogonType Interactive
Register-ScheduledTask -TaskName $taskName -Action $action -Trigger $trigger -Settings $settings -Principal $principal -Force | Out-Null
Write-Host "Task '$taskName' registrato: un backup ogni $EveryMinutes minuti."
