<#
.SYNOPSIS
  Verifica la salud del backend (Actuator) y del frontend; registra en logs\healthcheck.log.
  Devuelve código 1 si algún componente está caído (útil para el Programador de tareas).
#>
param(
    [string]$Backend = "http://localhost:8080",
    [string]$Frontend = "http://localhost:3000"
)
$raiz = Split-Path -Parent $PSScriptRoot
$dirLogs = Join-Path $raiz "logs"
New-Item -ItemType Directory -Force -Path $dirLogs | Out-Null
$log = Join-Path $dirLogs "healthcheck.log"
$ahora = Get-Date -Format "yyyy-MM-dd HH:mm:ss"
$estado = 0

try {
    $t = Measure-Command { $resp = Invoke-RestMethod -Uri "$Backend/actuator/health" -TimeoutSec 10 }
    if ($resp.status -eq "UP") {
        Add-Content $log ("{0} OK   backend  {1} ({2:N0} ms)" -f $ahora, $Backend, $t.TotalMilliseconds)
    } else {
        Add-Content $log "$ahora FAIL backend  estado=$($resp.status)"; $estado = 1
    }
} catch {
    Add-Content $log "$ahora FAIL backend  $($_.Exception.Message)"; $estado = 1
}

try {
    $r = Invoke-WebRequest -Uri "$Frontend/" -TimeoutSec 10 -UseBasicParsing -MaximumRedirection 0 -ErrorAction SilentlyContinue
    if ($r.StatusCode -in 200, 307, 308) { Add-Content $log "$ahora OK   frontend $Frontend" }
    else { Add-Content $log "$ahora FAIL frontend http=$($r.StatusCode)"; $estado = 1 }
} catch {
    Add-Content $log "$ahora FAIL frontend $($_.Exception.Message)"; $estado = 1
}

Get-Content $log -Tail 2
exit $estado
