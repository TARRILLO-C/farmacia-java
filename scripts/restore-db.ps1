<#
.SYNOPSIS
  Restaura farmacia_db desde un respaldo .sql.zip generado por backup-db.ps1.
.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\restore-db.ps1 -Archivo backups\farmacia_db_20261206_020000.sql.zip
#>
param(
    [Parameter(Mandatory = $true)][string]$Archivo,
    [string]$BaseDatos = "farmacia_db",
    [string]$Servidor = "127.0.0.1",
    [int]$Puerto = 3307,
    [string]$Usuario = "root",
    [string]$Password = $env:MYSQL_ROOT_PASSWORD,
    [string]$Mysql = "mysql"
)
$ErrorActionPreference = "Stop"
if (-not (Test-Path $Archivo)) { throw "No existe $Archivo" }
if (Test-Path "$Archivo.sha256") {
    $esperado = (Get-Content "$Archivo.sha256").Trim()
    if ((Get-FileHash $Archivo -Algorithm SHA256).Hash -ne $esperado) { throw "Checksum inválido: respaldo alterado o corrupto" }
}
$confirma = Read-Host "Se reemplazará $BaseDatos. Escriba RESTAURAR para continuar"
if ($confirma -ne "RESTAURAR") { Write-Output "Cancelado"; exit 1 }

& (Join-Path $PSScriptRoot "backup-db.ps1") -BaseDatos $BaseDatos -Servidor $Servidor -Puerto $Puerto -Usuario $Usuario -Password $Password

$tmp = Join-Path $env:TEMP ("sgf_restore_" + [guid]::NewGuid())
Expand-Archive -Path $Archivo -DestinationPath $tmp
$sql = Get-ChildItem $tmp -Filter *.sql | Select-Object -First 1
if (-not (Get-Command $Mysql -ErrorAction SilentlyContinue) -and (Test-Path "C:\xampp\mysql\bin\mysql.exe")) { $Mysql = "C:\xampp\mysql\bin\mysql.exe" }
$env:MYSQL_PWD = $Password
Get-Content $sql.FullName -Raw | & $Mysql "-h$Servidor" "-P$Puerto" "-u$Usuario" $BaseDatos
Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
Remove-Item $tmp -Recurse -Force
Write-Output "Restauración completada. Reinicie el backend."
