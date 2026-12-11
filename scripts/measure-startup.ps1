# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : measure-startup.ps1
#  Author     : Shaamil
#  Created    : 2026-12-10
#  Purpose    : Repeatable start-up benchmark for the Compose stack. Times the
#               image build, container creation, each service's first healthy
#               healthcheck, Eureka registration, the first authenticated
#               gateway call and (optionally) the smoke test, then appends one
#               CSV row of raw measurements to docs/benchmarks/startup-runs.csv.
#  Design ref : TRD Section 14 (compose), Remediation R00/R01
#  Traces to  : NFR9 (one-command start), Phase 8R gate 8R.0 / 8R.3
# ============================================================================
# Usage (PowerShell, repo root, Docker Desktop running):
#   .\scripts\measure-startup.ps1 -Mode cold [-Smoke]   # down -v, build --no-cache, up
#   .\scripts\measure-startup.ps1 -Mode warm [-Smoke]   # down (keep volumes/images), up
#
# "cold" deletes the stack's named volumes (pgdata, rabbitdata, imagedata):
# synthetic demo data only, re-seeded on the next start. It bypasses the
# Docker layer cache but keeps base images and the BuildKit Maven cache mount,
# so it measures compile + start, not dependency download. Say so whenever
# the numbers are quoted.

param(
    [Parameter(Mandatory = $true)][ValidateSet('cold', 'warm')][string]$Mode,
    [switch]$Smoke,
    [int]$TimeoutSeconds = 900,
    [string]$Api = 'http://localhost:8080'
)

# Not 'Stop': Windows PowerShell 5.1 turns docker's progress output on stderr
# into terminating errors. Native failures are checked with $LASTEXITCODE.
$ErrorActionPreference = 'Continue'
$RepoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $RepoRoot

# Services in compose order; minio (s3 profile) is not part of the default stack.
$Services = @('postgres', 'rabbitmq', 'discovery-server', 'api-gateway', 'auth-service',
    'patient-service', 'staff-service', 'imaging-service', 'workflow-service',
    'diagnosis-service', 'billing-service', 'audit-service', 'web-client')
# Spring applications expected in the Eureka registry once the stack is ready.
$EurekaApps = @('API-GATEWAY', 'AUTH-SERVICE', 'PATIENT-SERVICE', 'STAFF-SERVICE',
    'IMAGING-SERVICE', 'WORKFLOW-SERVICE', 'DIAGNOSIS-SERVICE', 'BILLING-SERVICE', 'AUDIT-SERVICE')
$PollSeconds = 2

function Get-Elapsed([datetime]$since) { [math]::Round(((Get-Date) - $since).TotalSeconds, 1) }

function Test-GatewayReady {
    try {
        $login = Invoke-RestMethod -Method Post -Uri "$Api/api/auth/login" -ContentType 'application/json' `
            -Body '{"username":"admin","password":"Admin@123"}' -TimeoutSec 5
        $headers = @{ Authorization = "Bearer $($login.token)" }
        Invoke-RestMethod -Uri "$Api/api/patients?size=1" -Headers $headers -TimeoutSec 5 | Out-Null
        return $true
    } catch { return $false }
}

function Get-RegisteredApps {
    try {
        # Eureka is not published to the host (R04): ask it from inside its container.
        $json = docker exec ims-discovery-server curl -fsS -m 5 -H 'Accept: application/json' http://localhost:8761/eureka/apps 2>$null
        if ($LASTEXITCODE -ne 0 -or -not $json) { return @() }
        $registry = ($json -join "") | ConvertFrom-Json
        return @($registry.applications.application |
            Where-Object { @($_.instance | Where-Object { $_.status -eq 'UP' }).Count -gt 0 } |
            ForEach-Object { $_.name })
    } catch { return @() }
}

$commit = (git rev-parse --short HEAD).Trim()
# The results CSV is tracked and appended to by every run, so it is not
# counted as a change to the code under test.
$dirty = if (git status --porcelain --untracked-files=no -- . ':(exclude)docs/benchmarks') { '+dirty' } else { '' }
$dockerInfo = docker info --format '{{.NCPU}}|{{.MemTotal}}|{{.ServerVersion}}'
$cpus, $memBytes, $dockerVersion = $dockerInfo.Split('|')
$memGb = [math]::Round([double]$memBytes / 1GB, 1)
Write-Host "Mode=$Mode commit=$commit$dirty docker=$dockerVersion cpus=$cpus mem=${memGb}GB"

# ---- reset ----------------------------------------------------------------
if ($Mode -eq 'cold') {
    docker compose --profile s3 down -v --remove-orphans 2>&1 | Out-Null
} else {
    docker compose down --remove-orphans 2>&1 | Out-Null
}

# ---- build ----------------------------------------------------------------
$buildSeconds = 0
if ($Mode -eq 'cold') {
    $buildStart = Get-Date
    docker compose build --no-cache
    if ($LASTEXITCODE -ne 0) { throw 'docker compose build failed' }
    $buildSeconds = Get-Elapsed $buildStart
    Write-Host "build: ${buildSeconds}s"
}

# ---- start ----------------------------------------------------------------
# `up -d` blocks until every depends_on condition (service_healthy) holds, so
# it runs in the background while health is polled; otherwise every service
# that becomes healthy before `up` returns would be timed at `up`'s return.
$upStart = Get-Date
$upProcess = Start-Process -FilePath 'docker' -ArgumentList 'compose', 'up', '-d' -NoNewWindow -PassThru
$null = $upProcess.Handle   # keeps ExitCode readable after the process ends
$createSeconds = $null

$healthyAt = @{}
$eurekaSeconds = $null
$gatewaySeconds = $null
while ((Get-Elapsed $upStart) -lt $TimeoutSeconds) {
    if ($null -eq $createSeconds -and $upProcess.HasExited) {
        if ($upProcess.ExitCode -ne 0) { throw "docker compose up failed (exit $($upProcess.ExitCode))" }
        $createSeconds = Get-Elapsed $upStart
        Write-Host "  docker compose up -d returned at ${createSeconds}s"
    }
    foreach ($service in $Services) {
        if ($healthyAt.ContainsKey($service)) { continue }
        $state = docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "ims-$service" 2>$null
        if ($state -eq 'healthy') {
            $healthyAt[$service] = Get-Elapsed $upStart
            Write-Host ("  {0,-18} healthy at {1}s" -f $service, $healthyAt[$service])
        } elseif ($state -eq 'unhealthy' -or $state -eq 'exited') {
            throw "$service is $state"
        }
    }
    if ($null -eq $eurekaSeconds) {
        $registered = Get-RegisteredApps
        if (@($EurekaApps | Where-Object { $registered -notcontains $_ }).Count -eq 0) {
            $eurekaSeconds = Get-Elapsed $upStart
            Write-Host "  all $($EurekaApps.Count) apps UP in Eureka at ${eurekaSeconds}s"
        }
    }
    if ($null -eq $gatewaySeconds -and (Test-GatewayReady)) {
        $gatewaySeconds = Get-Elapsed $upStart
        Write-Host "  first authenticated gateway call OK at ${gatewaySeconds}s"
    }
    if ($healthyAt.Count -eq $Services.Count -and $null -ne $eurekaSeconds -and $null -ne $gatewaySeconds -and $null -ne $createSeconds) { break }
    Start-Sleep -Seconds $PollSeconds
}
$allHealthy = if ($healthyAt.Count -eq $Services.Count) { ($healthyAt.Values | Measure-Object -Maximum).Maximum } else { $null }
if ($null -eq $allHealthy) { Write-Warning "timed out: healthy = $($healthyAt.Keys -join ', ')" }
# Ready = every container healthy AND the gateway serves an authenticated call
# (the gateway can only route once Eureka has the services, which lags health).
$readySeconds = if ($null -ne $allHealthy -and $null -ne $gatewaySeconds) { [math]::Max([double]$allHealthy, [double]$gatewaySeconds) } else { $null }
Write-Host "all healthy: ${allHealthy}s, ready: ${readySeconds}s (after up); build + ready: $([math]::Round($buildSeconds + [double]$readySeconds, 1))s"

# ---- smoke test -----------------------------------------------------------
$smokeSeconds = ''
$smokeResult = 'not-run'
if ($Smoke) {
    $bash = Join-Path ${env:ProgramFiles} 'Git\bin\bash.exe'
    $smokeStart = Get-Date
    & $bash scripts/smoke-test.sh
    $smokeResult = if ($LASTEXITCODE -eq 0) { 'pass' } else { 'fail' }
    $smokeSeconds = Get-Elapsed $smokeStart
    Write-Host "smoke test: $smokeResult in ${smokeSeconds}s"
}

# ---- record ---------------------------------------------------------------
$csvPath = Join-Path $RepoRoot 'docs/benchmarks/startup-runs.csv'
New-Item -ItemType Directory -Force (Split-Path $csvPath) | Out-Null
$row = [ordered]@{
    timestamp     = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ss')
    mode          = $Mode
    commit        = "$commit$dirty"
    docker        = $dockerVersion
    cpus          = $cpus
    mem_gb        = $memGb
    build_s       = $buildSeconds
    up_returned_s = $createSeconds
}
foreach ($service in $Services) { $row["${service}_s"] = $healthyAt[$service] }
$row['all_healthy_s'] = $allHealthy
$row['eureka_all_up_s'] = $eurekaSeconds
$row['gateway_first_ok_s'] = $gatewaySeconds
$row['ready_s'] = $readySeconds
$row['build_plus_ready_s'] = if ($null -ne $readySeconds) { [math]::Round($buildSeconds + $readySeconds, 1) } else { '' }
$row['smoke'] = $smokeResult
$row['smoke_s'] = $smokeSeconds
[pscustomobject]$row | Export-Csv -Path $csvPath -Append -NoTypeInformation -Encoding utf8
Write-Host "recorded in $csvPath"
if ($smokeResult -eq 'fail' -or $null -eq $readySeconds) { exit 1 }
