<#
.SYNOPSIS
  Respaldo de farmacia_db en Windows (XAMPP/MySQL local o contenedor Docker "sgf-mysql").
.DESCRIPTION
  Genera backups\farmacia_db_AAAAMMDD_HHMMSS.sql.zip + checksum SHA-256, verifica que el volcado
  terminó bien y elimina los respaldos con más de -RetencionDias días.
  Programarlo a diario con scripts\registrar-tareas-windows.ps1
.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\backup-db.ps1
#>
param(
    [string]$BaseDatos = "farmacia_db",
    [string]$Servidor = "127.0.0.1",
    [int]$Puerto = 3307,
    [string]$Usuario = "root",
    [string]$Password = $env:MYSQL_ROOT_PASSWORD,
    [string]$Contenedor = "sgf-mysql",
    [string]$Mysqldump = "mysqldump",
    [int]$RetencionDias = 14
)
$ErrorActionPreference = "Stop"
$raiz = Split-Path -Parent $PSScriptRoot
$dirBackups = if ($env:BACKUP_DIR) { $env:BACKUP_DIR } else { Join-Path $raiz "backups" }
New-Item -ItemType Directory -Force -Path $dirBackups | Out-Null
$log = Join-Path $dirBackups "backup.log"
function Write-Log([string]$msg) {
    $linea = "{0} [backup] {1}" -f (Get-Date -Format "yyyy-MM-dd HH:mm:ss"), $msg
    Add-Content -Path $log -Value $linea -Encoding utf8
    Write-Output $linea
}

$fecha = Get-Date -Format "yyyyMMdd_HHmmss"
$sql = Join-Path $dirBackups "${BaseDatos}_$fecha.sql"
$zip = "$sql.zip"
$opciones = @("--single-transaction", "--routines", "--triggers", "--events", "--default-character-set=utf8mb4")

Write-Log "Iniciando respaldo de $BaseDatos"
$usaDocker = $false
if (Get-Command docker -ErrorAction SilentlyContinue) {
    $nombres = docker ps --format "{{.Names}}" 2>$null
    $usaDocker = $nombres -contains $Contenedor
}
if ($usaDocker) {
    docker exec -e "MYSQL_PWD=$Password" $Contenedor mysqldump "-u$Usuario" @opciones $BaseDatos |
        Out-File -FilePath $sql -Encoding utf8
} else {
    if (-not (Get-Command $Mysqldump -ErrorAction SilentlyContinue)) {
        $xampp = "C:\xampp\mysql\bin\mysqldump.exe"
        if (Test-Path $xampp) { $Mysqldump = $xampp } else { throw "No se encontró mysqldump. Use -Mysqldump <ruta>." }
    }
    $env:MYSQL_PWD = $Password
    & $Mysqldump "-h$Servidor" "-P$Puerto" "-u$Usuario" @opciones "--result-file=$sql" $BaseDatos
    Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
}

if (-not (Test-Path $sql) -or (Get-Item $sql).Length -eq 0) { throw "El respaldo quedó vacío" }
if (-not ((Get-Content $sql -Tail 1) -match "Dump completed")) { throw "El volcado no terminó correctamente" }

Compress-Archive -Path $sql -DestinationPath $zip -Force
Remove-Item $sql
(Get-FileHash $zip -Algorithm SHA256).Hash | Out-File "$zip.sha256" -Encoding ascii
Write-Log ("OK: {0} ({1:N1} KB)" -f (Split-Path $zip -Leaf), ((Get-Item $zip).Length / 1KB))

$limite = (Get-Date).AddDays(-$RetencionDias)
$antiguos = Get-ChildItem $dirBackups -Filter "${BaseDatos}_*.sql.zip*" | Where-Object { $_.LastWriteTime -lt $limite }
$antiguos | Remove-Item -Force
Write-Log ("Rotación: {0} archivo(s) con más de {1} días eliminados" -f @($antiguos).Count, $RetencionDias)
