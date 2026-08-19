#requires -version 5
<#
.SYNOPSIS
  Dump batch-ingested petjari data to a SQL file so teammates can import it.

.DESCRIPTION
  Run after seed-data.ps1 has populated the DB. Auto-locates mysqldump
  (MySQL Server bin first, then PATH) and writes via --result-file to avoid
  PowerShell UTF-16 redirect corruption. (The earlier dump.err failure was
  caused by picking up MySQL Router's mysqldump, not MySQL Server's.)

  Default dumps the external batch tables (facilities, transaction_deals,
  buildings) data-only. facilities includes the HOSPITAL and
  DISABLED_FACILITY records unified by V7 alongside any other ingested types.
  (--no-create-info): teammates boot the app once so Flyway creates the tables,
  then import. Canonical steps: docs/runbook/external-data-batch.md.
  NOTE: ASCII-only on purpose (PowerShell 5.1 reads non-BOM .ps1 as CP949 and
  mojibake can break parsing).

.PARAMETER OutFile
  Output path. Default: docs/database/petjari-seed-data.sql
.PARAMETER DbName
  Database name. Default: petjari.
.PARAMETER User
  Database user. Defaults to PETJARI_BATCH_DB_USERNAME and is required.
.PARAMETER Password
  Database password. Defaults to PETJARI_BATCH_DB_PASSWORD and is required.
.PARAMETER Tables
  Tables to dump. Default: facilities, transaction_deals, buildings
.PARAMETER IncludeSchema
  Include CREATE TABLE too (schema + data). Default: data only.

.EXAMPLE
  ./scripts/dump-data.ps1
.EXAMPLE
  ./scripts/dump-data.ps1 -Tables facilities,transaction_deals,buildings,regions,properties -OutFile docs/database/petjari-full-seed.sql
#>
param(
  [string]$DbName   = 'petjari',
  [string]$User     = $env:PETJARI_BATCH_DB_USERNAME,
  [string]$Password = $env:PETJARI_BATCH_DB_PASSWORD,
  [string]$OutFile  = 'docs/database/petjari-seed-data.sql',
  [string[]]$Tables = @('facilities', 'transaction_deals', 'buildings'),
  [switch]$IncludeSchema
)

$ErrorActionPreference = 'Stop'

if ([string]::IsNullOrWhiteSpace($Password)) {
  throw 'Set PETJARI_BATCH_DB_PASSWORD or pass -Password. No password default is embedded.'
}
if ([string]::IsNullOrWhiteSpace($User)) {
  throw 'Set PETJARI_BATCH_DB_USERNAME or pass -User. No database user default is embedded.'
}

# 1) locate mysqldump (MySQL Server bin first, then PATH)
$candidates = @()
$candidates += Get-ChildItem 'C:\Program Files\MySQL\MySQL Server*\bin\mysqldump.exe' -ErrorAction SilentlyContinue |
  ForEach-Object { $_.FullName }
$candidates += 'mysqldump'

$dump = $null
foreach ($c in $candidates) {
  if ((Test-Path $c) -or (Get-Command $c -ErrorAction SilentlyContinue)) { $dump = $c; break }
}
if (-not $dump) {
  Write-Host 'mysqldump not found. Check the MySQL Server 8.0 install path.' -ForegroundColor Red
  Write-Host '  (Use MySQL Server bin mysqldump, NOT MySQL Router.)' -ForegroundColor Yellow
  exit 1
}
Write-Host "mysqldump: $dump" -ForegroundColor Cyan

# 2) absolutize output path
if (-not [System.IO.Path]::IsPathRooted($OutFile)) {
  $OutFile = Join-Path (Resolve-Path (Join-Path $PSScriptRoot '..')).Path $OutFile
}
$outDir = Split-Path -Parent $OutFile
if (-not (Test-Path $outDir)) { New-Item -ItemType Directory -Path $outDir -Force | Out-Null }

# 3) run mysqldump (utf8mb4, consistent snapshot)
$dumpArgs = @(
  "--user=$User",
  '--host=127.0.0.1',
  '--default-character-set=utf8mb4',
  '--skip-triggers',
  '--single-transaction',
  '--no-tablespaces',
  "--result-file=$OutFile"
)
if (-not $IncludeSchema) { $dumpArgs += '--no-create-info' }
$dumpArgs += $DbName
$dumpArgs += $Tables

Write-Host ("tables: {0}" -f ($Tables -join ', ')) -ForegroundColor Cyan
Write-Host ("data-only: {0} / out: {1}" -f (-not $IncludeSchema), $OutFile)

$previousMysqlPwd = $env:MYSQL_PWD
$dumpExitCode = 1
try {
  $env:MYSQL_PWD = $Password
  & $dump @dumpArgs
  $dumpExitCode = $LASTEXITCODE
} finally {
  $env:MYSQL_PWD = $previousMysqlPwd
}
if ($dumpExitCode -ne 0) {
  Write-Host "mysqldump failed (exit $dumpExitCode)" -ForegroundColor Red
  exit $dumpExitCode
}

$size = [math]::Round((Get-Item $OutFile).Length / 1MB, 1)
Write-Host "done: $OutFile ($size MB)" -ForegroundColor Green
Write-Host "import: mysql --user=$User --password --default-character-set=utf8mb4 $DbName < $OutFile"
