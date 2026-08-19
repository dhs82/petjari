#requires -version 5
<#
.SYNOPSIS
  Seed the local petjari DB by triggering retained batch ingestion jobs
  (hospitals, disabled facilities, RTMS real-estate deals).

.DESCRIPTION
  The app must already be running (mvn spring-boot:run, or IntelliJ Run).
  This script just calls the REST batch-trigger endpoints in a loop - the SAME
  calls a developer would otherwise make by hand. There is no magic: "all data"
  simply means looping over every sigungu x month x deal-type.

  Hospitals and disabled-facility records are legacy general-life data and are
  NOT veterinary or pet-service data. Data is NOT stored in git; each developer
  either runs this once, or imports a
  shared DB dump (see docs/runbook/external-data-batch.md).

  QUOTA NOTE: disabled facilities (data.go.kr) has a DAILY call quota. If you hit
  HTTP 429 the job stops; resume after the midnight (KST) reset. Hospitals and
  deals are limited only by time, so a full nationwide run just takes longer.

.PARAMETER BaseUrl
  App base URL. Default: http://localhost:8080/petjari

.PARAMETER Scope
  Sido-code filter for DEALS: 'all', or comma-separated 2-digit sido codes.
  Examples: '30' (Daejeon), '11,30' (Seoul + Daejeon).

.PARAMETER Months
  Comma-separated YYYYMM list for DEALS. Default: 202502

.PARAMETER Only
  Subset to run: any of hospitals,facilities,deals (comma-separated).
  Default: all three.

.PARAMETER AdminToken
  ADMIN JWT required by /api/batch/**. Read from PETJARI_ADMIN_TOKEN when omitted.

.EXAMPLE
  # Everything for Daejeon, Feb 2025
  ./seed-data.ps1 -Scope 30 -Months 202502

.EXAMPLE
  # Deals only, nationwide, three months
  ./seed-data.ps1 -Only deals -Scope all -Months 202412,202501,202502
#>
param(
  [string]$BaseUrl = 'http://localhost:8080/petjari',
  [string]$Scope   = 'all',
  [string[]]$Months = @('202502'),
  [string]$Only    = 'hospitals,facilities,deals',
  [string]$AdminToken = $env:PETJARI_ADMIN_TOKEN,
  # DEALS dealType 목록. 기본 8종(아파트·연립·오피스텔·단독다가구 × 매매/전월세).
  # 증분 적재 예: -Types OFFI_TRADE,OFFI_RENT,SH_TRADE,SH_RENT
  [string[]]$Types = @('APT_TRADE','APT_RENT','RH_TRADE','RH_RENT','OFFI_TRADE','OFFI_RENT','SH_TRADE','SH_RENT')
)

$api  = "$BaseUrl/api/batch"
$only = $Only.Split(',') | ForEach-Object { $_.Trim().ToLower() }

if ([string]::IsNullOrWhiteSpace($AdminToken)) {
  throw 'ADMIN JWT is required. Pass -AdminToken or set PETJARI_ADMIN_TOKEN.'
}

$adminHeaders = @{ Authorization = "Bearer $AdminToken" }

function Invoke-Batch([string]$path) {
  try {
    return Invoke-RestMethod -Method Post -Uri "$api/$path" -Headers $adminHeaders -TimeoutSec 600
  } catch {
    Write-Host "  ! FAILED $path -> $($_.Exception.Message)" -ForegroundColor Red
    return $null
  }
}

# 1) Hospitals - one nationwide job
if ($only -contains 'hospitals') {
  Write-Host 'Hospitals (nationwide)...' -ForegroundColor Cyan
  $r = Invoke-Batch 'hospitals/sync'
  if ($r) { Write-Host "  done: status=$($r.status)" }
}

# 2) Disabled facilities - one nationwide job (daily quota applies)
if ($only -contains 'facilities') {
  Write-Host 'Disabled facilities (nationwide, daily quota applies)...' -ForegroundColor Cyan
  $r = Invoke-Batch 'facilities/sync'
  if ($r) { Write-Host "  done: status=$($r.status)" }
}

# 3) RTMS deals - loop sigungu x month x dealType
if ($only -contains 'deals') {
  $sigunguPath = Join-Path $PSScriptRoot '..\backend\src\main\resources\data\sigungu.json'
  $sigungu = Get-Content -Raw -Path $sigunguPath -Encoding UTF8 | ConvertFrom-Json
  if ($Scope -ne 'all') {
    $sidos = $Scope.Split(',') | ForEach-Object { $_.Trim() }
    $sigungu = $sigungu | Where-Object { $sidos -contains $_.sido }
  }
  # 배열(-Months a,b,c)과 콤마 문자열(-Months 'a,b,c') 둘 다 견고하게 처리
  $months    = @($Months) | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim() } | Where-Object { $_ }
  $dealTypes = @($Types) | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim() } | Where-Object { $_ }
  $total     = $sigungu.Count * $months.Count * $dealTypes.Count
  Write-Host "RTMS deals: $($sigungu.Count) sigungu x $($months.Count) month(s) x $($dealTypes.Count) types = $total calls" -ForegroundColor Cyan

  $calls = 0; $written = 0
  foreach ($g in $sigungu) {
    foreach ($m in $months) {
      $line = "  $($g.code) $($m):"
      foreach ($t in $dealTypes) {
        $calls++
        $r = Invoke-Batch "deals/sync?dealType=$t&lawdCd=$($g.code)&dealYmd=$m&numOfRows=1000&maxPages=5"
        $w = if ($r -and $null -ne $r.dealSyncStep) { $r.dealSyncStep.write } else { 'ERR' }
        if ($w -is [int]) { $written += $w }
        $line += " $t=$w"
      }
      Write-Host $line
    }
  }
  Write-Host "  deals written: $written  ($calls calls)" -ForegroundColor Green
}

Write-Host 'Seed complete.' -ForegroundColor Green
