<#
.SYNOPSIS
  Respaldo de la base de datos de D'PAO Cookies con mysqldump.

.DESCRIPTION
  Crea respaldos\<base>-AAAAMMDD-HHMM.sql con la estructura y los datos de la base.
  Usa --single-transaction: el respaldo es consistente sin detener la aplicación.
  La contraseña se lee de la variable DPAO_DB_PASSWORD (nunca se escribe aquí).
  Guarda solo los últimos 7 respaldos de esa base.

.EXAMPLE
  $env:DPAO_DB_PASSWORD = '...'   # la clave de su usuario de MySQL
  .\scripts\respaldo.ps1 -BaseDatos dpao_demo
#>
param(
    [string]$BaseDatos = 'dpao_demo',
    [string]$Usuario = $(if ($env:DPAO_DB_USER) { $env:DPAO_DB_USER } else { 'dpao' }),
    [string]$Servidor = '127.0.0.1',
    [int]$Puerto = 3306,
    [string]$Carpeta = (Join-Path $PSScriptRoot '..\respaldos'),
    [string]$MySqlBin = 'C:\Program Files\MySQL\MySQL Server 8.4\bin'
)

$ErrorActionPreference = 'Stop'
$mysqldump = Join-Path $MySqlBin 'mysqldump.exe'
if (-not (Test-Path $mysqldump)) { throw "No se encontró mysqldump en $MySqlBin. Indique la carpeta con -MySqlBin." }
if (-not $env:DPAO_DB_PASSWORD) { throw 'Defina la variable DPAO_DB_PASSWORD antes de ejecutar el respaldo.' }

New-Item -ItemType Directory -Force $Carpeta | Out-Null
$archivo = Join-Path (Resolve-Path $Carpeta) ("{0}-{1}.sql" -f $BaseDatos, (Get-Date -Format 'yyyyMMdd-HHmm'))

# mysqldump toma la clave de MYSQL_PWD: así no aparece en la línea de comandos.
$env:MYSQL_PWD = $env:DPAO_DB_PASSWORD
try {
    & $mysqldump --host=$Servidor --port=$Puerto --user=$Usuario `
        --single-transaction --routines --triggers --no-tablespaces --column-statistics=0 `
        --default-character-set=utf8mb4 --result-file="$archivo" $BaseDatos
    if ($LASTEXITCODE -ne 0) { throw "mysqldump terminó con código $LASTEXITCODE." }
} finally {
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}

# Rotación: se conservan los 7 respaldos más recientes de esta base.
Get-ChildItem $Carpeta -Filter "$BaseDatos-*.sql" | Sort-Object Name -Descending |
    Select-Object -Skip 7 | Remove-Item

$tamano = [math]::Round((Get-Item $archivo).Length / 1KB, 1)
Write-Host "Respaldo listo: $archivo ($tamano KB)"
