<#
.SYNOPSIS
  Registra en el Programador de tareas de Windows (equivalente a cron) las tareas de mantenimiento:
    - SGF-Backup-Diario   : backup-db.ps1 todos los días a las 02:00
    - SGF-HealthCheck     : healthcheck.ps1 cada 5 minutos
  Ejecutar UNA vez en una consola de PowerShell como Administrador.
  Para quitarlas: Unregister-ScheduledTask -TaskName SGF-Backup-Diario,SGF-HealthCheck -Confirm:$false
#>
$ErrorActionPreference = "Stop"
$scripts = $PSScriptRoot

$backup = New-ScheduledTaskAction -Execute "powershell.exe" `
    -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$scripts\backup-db.ps1`""
Register-ScheduledTask -TaskName "SGF-Backup-Diario" -Action $backup `
    -Trigger (New-ScheduledTaskTrigger -Daily -At 2:00am) `
    -Settings (New-ScheduledTaskSettingsSet -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Hours 1)) `
    -Description "Respaldo diario de farmacia_db con rotación de 14 días" -Force | Out-Null

$health = New-ScheduledTaskAction -Execute "powershell.exe" `
    -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$scripts\healthcheck.ps1`""
$cada5 = New-ScheduledTaskTrigger -Once -At (Get-Date) -RepetitionInterval (New-TimeSpan -Minutes 5)
Register-ScheduledTask -TaskName "SGF-HealthCheck" -Action $health -Trigger $cada5 `
    -Description "Verificación de salud del SGF cada 5 minutos" -Force | Out-Null

Get-ScheduledTask -TaskName "SGF-*" | Select-Object TaskName, State
