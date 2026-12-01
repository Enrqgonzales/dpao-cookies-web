<#
.SYNOPSIS
  Restaura un respaldo hecho con scripts\respaldo.ps1.

.DESCRIPTION
  Carga el archivo .sql en la base indicada. Las tablas del respaldo REEMPLAZAN a las que
  tengan el mismo nombre en esa base, por eso se pide escribir el nombre de la base para
  confirmar. Para revisar un respaldo sin tocar los datos actuales, restaure en una base nueva
  (por ejemplo dpao_prueba) creada antes en MySQL.
  La contraseña se lee de la variable DPAO_DB_PASSWORD (nunca se escribe aquí).

.EXAMPLE
  $env:DPAO_DB_PASSWORD = '...'
  .\scripts\restaurar.ps1 -Archivo .\respaldos\dpao_demo-20261201-1800.sql -BaseDatos dpao_prueba
#>
param(
    [Parameter(Mandatory = $true)][string]$Archivo,
    [Parameter(Mandatory = $true)][string]$BaseDatos,
    [string]$Usuario = $(if ($env:DPAO_DB_USER) { $env:DPAO_DB_USER } else { 'dpao' }),
    [string]$Servidor = '127.0.0.1',
    [int]$Puerto = 3306,
    [string]$MySqlBin = 'C:\Program Files\MySQL\MySQL Server 8.4\bin',
    # Solo para uso sin preguntas (por ejemplo, una prueba automática): ya se confirmó antes.
    [switch]$Confirmado
)

$ErrorActionPreference = 'Stop'
$mysql = Join-Path $MySqlBin 'mysql.exe'
if (-not (Test-Path $mysql)) { throw "No se encontró mysql en $MySqlBin. Indique la carpeta con -MySqlBin." }
if (-not (Test-Path $Archivo)) { throw "No existe el respaldo $Archivo." }
if (-not $env:DPAO_DB_PASSWORD) { throw 'Defina la variable DPAO_DB_PASSWORD antes de restaurar.' }

if (-not $Confirmado) {
    $respuesta = Read-Host "Se reemplazarán las tablas de '$BaseDatos'. Escriba el nombre de la base para continuar"
    if ($respuesta -ne $BaseDatos) { Write-Host 'Restauración cancelada.'; exit 1 }
}

$ruta = (Resolve-Path $Archivo).Path -replace '\\', '/'
$env:MYSQL_PWD = $env:DPAO_DB_PASSWORD
try {
    & $mysql --host=$Servidor --port=$Puerto --user=$Usuario --default-character-set=utf8mb4 `
        --database=$BaseDatos --execute="source $ruta"
    if ($LASTEXITCODE -ne 0) { throw "mysql terminó con código $LASTEXITCODE." }
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}
Write-Host "Restauración lista en '$BaseDatos' desde $Archivo"
