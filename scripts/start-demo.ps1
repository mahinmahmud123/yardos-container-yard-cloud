<#
.SYNOPSIS
    Starts the complete YARDOS container-yard stack: Nacos, six Spring Boot
    services, and the Vue 3 control tower.

.DESCRIPTION
    Builds the Maven reactor when artifacts are missing (or when -Build is set),
    launches Nacos in standalone mode, seeds the Nacos dataIds used by the demo,
    starts the services in dependency order, waits for actuator health, and then
    launches Vite on port 5173.

    PIDs and ports are recorded in .run/stack.json so stop-demo.ps1 can shut the
    stack down cleanly. All service output is redirected to logs/.

.PARAMETER Build
    Force a fresh Maven package before starting.

.PARAMETER SkipBuild
    Never invoke Maven; fail if a service jar is missing.

.PARAMETER SkipFrontend
    Start only the backend stack (useful for API-only smoke tests).

.PARAMETER ResetData
    Delete the data/ directory before starting. Requires the stack to be stopped
    first unless -Force is also supplied.

.PARAMETER Force
    Stop anything currently listening on the demo ports before starting.

.PARAMETER NoBrowser
    Do not open the control tower in the default browser.

.PARAMETER Also
    Start extra services in any mode, for example -Also audit. Accepted values:
    audit (8088), notification (8091), container-b (8082) or a backend port.

.EXAMPLE
    .\start-demo.ps1 -Mode Demo -Also audit

.EXAMPLE
    .\start-demo.ps1

.EXAMPLE
    .\start-demo.ps1 -ResetData -Build -Force
#>
[CmdletBinding()]
param(
    [switch]$Build,
    [switch]$SkipBuild,
    [switch]$SkipFrontend,
    [switch]$ResetData,
    [switch]$Force,
    [switch]$NoBrowser,
    [ValidateSet('mysql', 'h2')]
    [string]$Database = 'mysql',
    [ValidateSet('Lite', 'Demo', 'Core')]
    [string]$Mode = 'Core',
    [string[]]$Also = @(),
    [switch]$WithSentinel,
    [switch]$AllowLowMemory
)

$ErrorActionPreference = 'Stop'
$pathsFile = if (Test-Path (Join-Path $PSScriptRoot '_paths.ps1')) { Join-Path $PSScriptRoot '_paths.ps1' } else { Join-Path $PSScriptRoot 'scripts\_paths.ps1' }
. $pathsFile
$repoRoot = $RepoRoot
$logDir = Join-Path $repoRoot 'logs'
$runDir = Join-Path $repoRoot '.run'
$dataDir = Join-Path $repoRoot 'data'
$stateFile = Join-Path $runDir 'stack.json'
$mysqlIni = Join-Path $repoRoot 'scripts\mysql-lowmem.ini'
$mysqlHome = $null
$mysqlData = if ($env:YARD_MYSQL_DATA) { $env:YARD_MYSQL_DATA } else { Join-Path $dataDir 'mysql' }

$backendPorts = @(8080, 8081, 8082, 8083, 8084, 8085, 8086, 8087, 8088, 8089, 8090, 8091)
$frontendPort = 5173
$nacosPort = 8848

# AI services call Groq through the local Windows proxy. Local/private hosts
# bypass it so Feign, Nacos and actuator traffic stay direct.
$llmProxyJvmArgs = @(
    '-Dhttps.proxyHost=127.0.0.1',
    '-Dhttps.proxyPort=7897',
    '-Dhttp.proxyHost=127.0.0.1',
    '-Dhttp.proxyPort=7897',
    '-Dhttp.nonProxyHosts=localhost|127.*|[::1]|10.*|172.16.*|172.17.*|172.18.*|172.19.*|172.20.*|172.21.*|172.22.*|172.23.*|172.24.*|172.25.*|172.26.*|172.27.*|172.28.*|172.29.*|172.30.*|172.31.*|192.168.*'
)

# Lite: gateway, auth, one container instance, driver, dispatch and billing.
# Demo: Lite plus customs, the AI agent and the i18n service.
# Core: every declared module (adds the second container, audit and notifications).
# -Also adds individual services to any mode without changing the mode list,
# for example -Also audit (8088) or -Also audit,notification.
$modePorts = switch ($Mode) {
    'Lite' { @(8081, 8085, 8080, 8084, 8083, 8087) }
    'Demo' { @(8081, 8085, 8080, 8084, 8083, 8087, 8086, 8089, 8090) }
    default { $backendPorts }
}
$alsoPortMap = @{
    'audit'        = 8088
    'notification' = 8091
    'container-b'  = 8082
    'containerb'   = 8082
}
$extraPorts = @()
foreach ($item in $Also) {
    $key = $item.Trim().ToLowerInvariant()
    if ($alsoPortMap.ContainsKey($key)) {
        $extraPorts += $alsoPortMap[$key]
    } elseif ($key -match '^\d+$' -and $backendPorts -contains [int]$key) {
        $extraPorts += [int]$key
    } else {
        throw ("Unknown -Also service '{0}'. Use audit, notification, container-b or a backend port." -f $item)
    }
}
$activePorts = @($backendPorts | Where-Object { ($modePorts -contains $_) -or ($extraPorts -contains $_) })
$portServiceNames = @{
    8080 = 'yard-container-service'; 8081 = 'yard-gate-service'; 8082 = 'yard-container-service'
    8083 = 'yard-dispatch-service'; 8084 = 'yard-driver-service'; 8085 = 'yard-auth-service'
    8086 = 'yard-customs-service'; 8087 = 'yard-billing-service'; 8088 = 'yard-audit-service'
    8089 = 'yard-ai-agent-service'; 8090 = 'yard-i18n-service'; 8091 = 'yard-notification-service'
}
$expectedServiceNames = @($activePorts | ForEach-Object { $portServiceNames[[int]$_] } | Where-Object { $_ } | Select-Object -Unique)
$gateJvmArgs = @("-Dyard.mode=$Mode", "-Dyard.expected-services=$($expectedServiceNames -join ',')")

# ---------------------------------------------------------------------------
# Toolchain discovery
# ---------------------------------------------------------------------------
$javaExe = Resolve-JavaExe
$env:JAVA_HOME = Split-Path (Split-Path $javaExe -Parent) -Parent
try { $mvnCmd = Resolve-MavenCmd } catch { $mvnCmd = $null }
$nacosHome = Resolve-NacosHome
$nacosStartup = if ($nacosHome) { Join-Path $nacosHome 'bin\startup.cmd' } else { $null }

$frontendRoot = $FrontendDir
$nodeExe = $null
$nodeCommand = Get-Command node.exe -ErrorAction SilentlyContinue
if ($nodeCommand) { $nodeExe = $nodeCommand.Source }
if (-not $nodeExe) {
    $portableRoot = Join-Path $env:TEMP 'opencode\node'
    $portableDir = Join-Path $portableRoot 'node-v20.18.1-win-x64'
    $portableNode = Join-Path $portableDir 'node.exe'
    $portableZip = Join-Path $portableRoot 'node.zip'
    if (-not (Test-Path $portableNode) -and (Test-Path $portableZip)) {
        Write-Host '  Extracting the cached portable Node runtime...' -ForegroundColor DarkGray
        try {
            Expand-Archive -Path $portableZip -DestinationPath $portableRoot -Force
        } catch {
            Write-Warning ("Could not extract {0}: {1}" -f $portableZip, $_.Exception.Message)
        }
    }
    if (Test-Path $portableNode) { $nodeExe = $portableNode }
}
if (-not $nodeExe) {
    $systemNode = 'C:\Program Files\nodejs\node.exe'
    if (Test-Path $systemNode) { $nodeExe = $systemNode }
}
$npmCmd = $null
if ($nodeExe) {
    $candidateNpm = Join-Path (Split-Path $nodeExe -Parent) 'npm.cmd'
    if (Test-Path $candidateNpm) { $npmCmd = $candidateNpm }
}

# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------
$script:started = New-Object System.Collections.ArrayList

function Write-Step([string]$Message) {
    Write-Host ''
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Test-Port([int]$Port) {
    $connection = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    return [bool]$connection
}

function Get-YardDbSetting([string]$Name, [string]$Default) {
    foreach ($scope in @('Process', 'User', 'Machine')) {
        $value = [Environment]::GetEnvironmentVariable($Name, $scope)
        if ($value) { return $value }
    }
    return $Default
}

function Start-YardMysql {
    if (Test-Port 3306) {
        Write-Host '  [ok] MySQL is already listening on 3306' -ForegroundColor Green
        return
    }
    $mysqlHome = Resolve-MysqlHome
    if (-not $mysqlHome) {
        throw 'MySQL is not running on 3306 and YARD_MYSQL_HOME is not set. Start the MySQL service (default MySQL80, override with YARD_MYSQL_SERVICE) or set YARD_MYSQL_HOME to the MySQL 8.4 install folder.'
    }
    $server = Join-Path $mysqlHome 'bin\mysqld.exe'
    if (-not (Test-Path $server)) {
        throw ("MySQL is not running on 3306 and no portable server was found at {0}. Start the MySQL service or set YARD_MYSQL_HOME." -f $mysqlHome)
    }
    if (-not (Test-Path $mysqlData)) { New-Item -ItemType Directory -Path $mysqlData | Out-Null }
    Write-Step 'Starting portable MySQL 8'
    $arguments = '--defaults-file="' + $mysqlIni + '" --basedir="' + $mysqlHome + '" --datadir="' + $mysqlData + '" --console'
    Start-Process -FilePath $server -ArgumentList $arguments `
        -RedirectStandardOutput (Join-Path $logDir 'mysql.out.log') `
        -RedirectStandardError (Join-Path $logDir 'mysql.err.log') `
        -WindowStyle Hidden | Out-Null
    Wait-Tcp 'MySQL' 3306 90
}

function Invoke-YardMysql([string]$Sql) {
    $client = Resolve-MysqlExe 'mysql.exe'
    if (-not (Test-Path $client)) {
        throw ("The MySQL client was not found at {0}. Set YARD_MYSQL_HOME to the MySQL installation directory." -f $client)
    }
    $user = Get-YardDbSetting 'YARD_DB_USER' 'yard_app'
    $password = Get-YardDbSetting 'YARD_DB_PASSWORD' ''
    $previousPwd = $env:MYSQL_PWD
    $previousAction = $ErrorActionPreference
    try {
        $env:MYSQL_PWD = $password
        $ErrorActionPreference = 'Continue'
        & $client -u $user --protocol=tcp -h 127.0.0.1 -P 3306 --default-character-set=utf8mb4 -e $Sql 2>&1 | Out-Null
        $code = $LASTEXITCODE
    } finally {
        $env:MYSQL_PWD = $previousPwd
        $ErrorActionPreference = $previousAction
    }
    if ($code -ne 0) {
        throw 'MySQL command failed. Check that YARD_DB_USER and YARD_DB_PASSWORD belong to a user with rights on the yard_* schemas.'
    }
}

function Reset-YardMysql {
    $schemas = @('yard_auth', 'yard_container', 'yard_driver', 'yard_dispatch', 'yard_customs', 'yard_billing', 'yard_audit', 'yard_agent', 'yard_i18n', 'yard_notification')
    $sql = ($schemas | ForEach-Object {
        "DROP DATABASE IF EXISTS $_; CREATE DATABASE $_ CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
    }) -join ' '
    Write-Step 'Resetting the MySQL schemas'
    Invoke-YardMysql $sql
}

function Stop-Port([int]$Port) {
    $owners = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty OwningProcess -Unique
    foreach ($owner in $owners) {
        if ($owner -and $owner -ne 0) {
            Stop-Process -Id $owner -Force -ErrorAction SilentlyContinue
        }
    }
}

function Save-State {
    if (-not (Test-Path $runDir)) { New-Item -ItemType Directory -Path $runDir | Out-Null }
    $payload = [pscustomobject]@{
        startedAt  = (Get-Date).ToString('o')
        repoRoot   = $repoRoot
        processes  = @($script:started)
    }
    $payload | ConvertTo-Json -Depth 4 | Set-Content -Path $stateFile -Encoding UTF8
}

function Show-LogTail([string]$Key, [int]$Lines = 20) {
    $errorLog = Join-Path $logDir ($Key + '.err.log')
    $outLog = Join-Path $logDir ($Key + '.out.log')
    foreach ($file in @($errorLog, $outLog)) {
        if (Test-Path $file) {
            $content = Get-Content $file -Tail $Lines -ErrorAction SilentlyContinue
            if ($content) {
                Write-Host "--- $file (tail) ---" -ForegroundColor DarkGray
                $content | ForEach-Object { Write-Host $_ -ForegroundColor DarkGray }
            }
        }
    }
}

function Wait-HttpHealthy([string]$Name, [int]$Port, [int]$TimeoutSeconds = 90) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    $lastError = $null
    while ((Get-Date) -lt $deadline) {
        if (Test-Port $Port) {
            try {
                $response = Invoke-RestMethod -Uri ("http://127.0.0.1:{0}/actuator/health" -f $Port) -TimeoutSec 3
                if ($response.status -eq 'UP') {
                    Write-Host ("  [ok] {0} healthy on {1}" -f $Name, $Port) -ForegroundColor Green
                    return
                }
                $lastError = "status=$($response.status)"
            } catch {
                $lastError = $_.Exception.Message
            }
        }
        Start-Sleep -Milliseconds 1200
    }
    throw ("{0} did not become healthy on port {1} within {2}s ({3}). Check logs." -f $Name, $Port, $TimeoutSeconds, $lastError)
}

function Wait-Tcp([string]$Name, [int]$Port, [int]$TimeoutSeconds = 90) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-Port $Port) {
            Write-Host ("  [ok] {0} listening on {1}" -f $Name, $Port) -ForegroundColor Green
            return
        }
        Start-Sleep -Milliseconds 800
    }
    throw ("{0} did not start listening on port {1} within {2}s." -f $Name, $Port, $TimeoutSeconds)
}

function Start-YardService {
    param(
        [string]$Key,
        [string]$DisplayName,
        [string]$Jar,
        [int]$Port,
        [string[]]$ExtraArgs = @(),
        [string[]]$JvmArgs = @(),
        [int]$MaxHeapMb = 192
    )
    $outLog = Join-Path $logDir ($Key + '.out.log')
    $errLog = Join-Path $logDir ($Key + '.err.log')
    $arguments = @(
        '-Xms64m',
        ("-Xmx{0}m" -f $MaxHeapMb),
        '-XX:+UseSerialGC',
        '-XX:TieredStopAtLevel=1',
        '-Dspring.datasource.hikari.maximum-pool-size=3',
        '-Dserver.tomcat.threads.max=20',
        '-Dfile.encoding=UTF-8'
    ) + $JvmArgs + @(
        '-jar',
        ('"' + $Jar + '"')
    ) + $ExtraArgs

    $process = Start-Process -FilePath $javaExe `
        -ArgumentList $arguments `
        -WorkingDirectory $repoRoot `
        -RedirectStandardOutput $outLog `
        -RedirectStandardError $errLog `
        -WindowStyle Hidden `
        -PassThru

    $null = $script:started.Add([pscustomobject]@{
        key  = $Key
        name = $DisplayName
        pid  = $process.Id
        port = $Port
        kind = 'java'
    })
    Save-State
    Write-Host ("  launched {0} (pid {1}, port {2})" -f $DisplayName, $process.Id, $Port) -ForegroundColor DarkGray
}

function Resolve-ServiceJar([string]$Module) {
    $target = Join-Path (Join-Path $BackendDir $Module) 'target'
    if (-not (Test-Path $target)) { return $null }
    $jar = Get-ChildItem -Path $target -Filter '*.jar' -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notmatch 'original' -and $_.Name -notmatch 'sources' -and $_.Name -notmatch 'javadoc' } |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if ($jar) { return $jar.FullName }
    return $null
}

function Publish-NacosConfig([string]$DataId, [string]$Content) {
    $uri = 'http://127.0.0.1:8848/nacos/v1/cs/configs'
    $body = @{
        dataId  = $DataId
        group   = 'DEFAULT_GROUP'
        content = $Content
        type    = 'yaml'
    }
    for ($attempt = 1; $attempt -le 15; $attempt++) {
        try {
            $result = Invoke-RestMethod -Method Post -Uri $uri -Body $body -TimeoutSec 8
            if ("$result" -eq 'true') {
                Write-Host ("  [ok] Nacos config seeded: {0}" -f $DataId) -ForegroundColor Green
                return $true
            }
        } catch {
            Start-Sleep -Seconds 1
        }
    }
    Write-Warning ("Could not seed Nacos config {0}; services will use their local defaults." -f $DataId)
    return $false
}

# ---------------------------------------------------------------------------
# Pre-flight
# ---------------------------------------------------------------------------
Write-Host ''
Write-Host '  YARDOS - Container Yard Dispatch & Logistics Control Tower' -ForegroundColor Green
Write-Host '  Spring Cloud microservices + Vue 3 operations console' -ForegroundColor DarkGray
Write-Host ("  repo: {0}" -f $repoRoot) -ForegroundColor DarkGray
Write-Host ("  java: {0}" -f $javaExe) -ForegroundColor DarkGray

if (-not (Test-Path $logDir)) { New-Item -ItemType Directory -Path $logDir | Out-Null }
if (-not (Test-Path $runDir)) { New-Item -ItemType Directory -Path $runDir | Out-Null }

$env:YARD_DB_PROFILE = $Database
if ($Database -eq 'mysql') {
    $env:YARD_DB_USER = Get-YardDbSetting 'YARD_DB_USER' 'yard_app'
    $env:YARD_DB_PASSWORD = Get-YardDbSetting 'YARD_DB_PASSWORD' ''
    if (-not $env:YARD_DB_PASSWORD) {
        throw 'YARD_DB_PASSWORD is not set. Add it as a user environment variable before starting MySQL mode.'
    }
    Start-YardMysql
} elseif ($ResetData -and (Test-Path $dataDir)) {
    Write-Step 'Resetting H2 data directory'
    Remove-Item -Path $dataDir -Recurse -Force
}
if ($Database -eq 'mysql' -and $ResetData) { Reset-YardMysql }

$requiredPorts = @($activePorts)
if (-not $SkipFrontend) { $requiredPorts += $frontendPort }
$busyPorts = @($requiredPorts | Where-Object { Test-Port $_ })
if ($busyPorts.Count -gt 0) {
    if ($Force) {
        Write-Step "Stopping processes that already own ports: $($busyPorts -join ', ')"
        foreach ($port in $busyPorts) { Stop-Port $port }
        Start-Sleep -Seconds 2
    } else {
        throw ("Ports already in use: {0}. Run .\stop-demo.ps1 first, or rerun with -Force." -f ($busyPorts -join ', '))
    }
}

# The demo laptop has 8 GB RAM. Refuse to start a mode that cannot fit.
$freeDiskGb = [math]::Round((Get-PSDrive C).Free / 1GB, 1)
$osInfo = Get-CimInstance Win32_OperatingSystem
$freeRamGb = [math]::Round($osInfo.FreePhysicalMemory / 1MB, 1)
Write-Host ("  mode: {0} ({1} services), free disk {2} GB, free RAM {3} GB" -f $Mode, $activePorts.Count, $freeDiskGb, $freeRamGb) -ForegroundColor DarkGray
if ($freeDiskGb -lt 5) {
    throw ("Only {0} GB free on C:. At least 5 GB is required before starting the stack." -f $freeDiskGb)
}
if ($freeRamGb -lt 1.2) {
    if ($AllowLowMemory) {
        Write-Host ("  warning: only {0} GB free RAM; starting anyway because -AllowLowMemory was set." -f $freeRamGb) -ForegroundColor Yellow
    } else {
        throw ("Only {0} GB free RAM. At least 1.2 GB is required; stop other applications and retry, or add -AllowLowMemory." -f $freeRamGb)
    }
}

# ---------------------------------------------------------------------------
# Build
# ---------------------------------------------------------------------------
$modules = @(
    @{ Module = 'yard-auth-service';      Port = 8085; Extra = @() },
    @{ Module = 'yard-container-service'; Port = 8080; Extra = @('--server.port=8080') },
    @{ Module = 'yard-container-service'; Port = 8082; Extra = @('--server.port=8082') },
    @{ Module = 'yard-driver-service';    Port = 8084; Extra = @() },
    @{ Module = 'yard-dispatch-service';  Port = 8083; Extra = @() },
    @{ Module = 'yard-customs-service';   Port = 8086; Extra = @() },
    @{ Module = 'yard-ai-agent-service';  Port = 8089; Extra = @() },
    @{ Module = 'yard-billing-service';   Port = 8087; Extra = @() },
    @{ Module = 'yard-audit-service';     Port = 8088; Extra = @() },
    @{ Module = 'yard-i18n-service';      Port = 8090; Extra = @() },
    @{ Module = 'yard-notification-service'; Port = 8091; Extra = @() },
    @{ Module = 'yard-gate-service';      Port = 8081; Extra = @() }
)
$modules = @($modules | Where-Object { $activePorts -contains $_.Port })

$missingJars = @()
foreach ($module in $modules) {
    $jar = Resolve-ServiceJar $module.Module
    if (-not $jar) { $missingJars += $module.Module }
    $module.Jar = $jar
}

$needBuild = $Build -or ($missingJars.Count -gt 0)
if ($needBuild) {
    if ($SkipBuild) {
        throw ("Missing service jars: {0}. Remove -SkipBuild or run mvn package." -f ($missingJars -join ', '))
    }
    if (-not $mvnCmd) {
        throw 'Maven was not found. Set MAVEN_HOME or add mvn.cmd to PATH.'
    }
    Write-Step 'Building the Maven reactor (tests skipped)'
    Push-Location $repoRoot
    try {
        & $mvnCmd -B -DskipTests package 2>&1 | Tee-Object -FilePath (Join-Path $logDir 'maven-build.log') | ForEach-Object {
            if ($_ -match '^\[ERROR\]') { Write-Host $_ -ForegroundColor Red }
        }
        if ($LASTEXITCODE -ne 0) {
            throw 'Maven build failed. See logs/maven-build.log.'
        }
    } finally {
        Pop-Location
    }
    foreach ($module in $modules) {
        $module.Jar = Resolve-ServiceJar $module.Module
        if (-not $module.Jar) { throw ("Build finished but no jar was produced for {0}." -f $module.Module) }
    }
} else {
    Write-Host '  Using existing service jars (pass -Build to rebuild).' -ForegroundColor DarkGray
}

# ---------------------------------------------------------------------------
# Nacos
# ---------------------------------------------------------------------------
if (-not (Test-Port $nacosPort)) {
    if (-not (Test-Path $nacosStartup)) {
        throw ("Nacos startup.cmd was not found at {0}. Set YARD_NACOS_HOME to the Nacos installation directory." -f $nacosStartup)
    }
    Write-Step 'Starting Nacos 2.3.0 in standalone mode'
    $env:JAVA_HOME = Split-Path (Split-Path $javaExe -Parent) -Parent
    Start-Process -FilePath 'cmd.exe' `
        -ArgumentList @('/c', 'startup.cmd', '-m', 'standalone') `
        -WorkingDirectory (Join-Path $nacosHome 'bin') `
        -WindowStyle Hidden | Out-Null
    Wait-Tcp 'Nacos' $nacosPort 120
    Start-Sleep -Seconds 2
} else {
    Write-Step 'Nacos is already running on 8848'
}

# The Nacos client registration is fatal when the server's gRPC channel is not
# ready yet, so wait for the readiness endpoint before any service boots.
$nacosReady = $false
for ($attempt = 1; $attempt -le 30; $attempt++) {
    try {
        $ready = Invoke-WebRequest -Uri 'http://127.0.0.1:8848/nacos/v1/console/health/readiness' -UseBasicParsing -TimeoutSec 3
        if ($ready.StatusCode -eq 200) { $nacosReady = $true; break }
    } catch {
        Start-Sleep -Seconds 1
    }
}
if (-not $nacosReady) { throw 'Nacos did not become ready on 8848.' }

if ($WithSentinel) {
    $dashboardJar = if ($env:SENTINEL_DASHBOARD_JAR) { $env:SENTINEL_DASHBOARD_JAR } else { Join-Path $repoRoot 'tools\sentinel-dashboard-1.8.7.jar' }
    if (Test-Path $dashboardJar) {
        Write-Step 'Starting the Sentinel dashboard (8858)'
        $sentinelProcess = Start-Process -FilePath $javaExe `
            -ArgumentList @('-Xms64m', '-Xmx160m', '-Dserver.port=8858', '-Dcsp.sentinel.dashboard.server=127.0.0.1:8858', '-jar', ('"' + $dashboardJar + '"')) `
            -WorkingDirectory $repoRoot -WindowStyle Hidden -PassThru
        $null = $script:started.Add([pscustomobject]@{
            key = 'sentinel-8858'; name = 'Sentinel dashboard'; pid = $sentinelProcess.Id; port = 8858; kind = 'java'
        })
        Save-State
        Wait-Tcp 'Sentinel dashboard' 8858 90
    } else {
        Write-Warning ("Sentinel dashboard jar was not found at {0}; the stack starts without it." -f $dashboardJar)
    }
} else {
    Write-Host '  Sentinel dashboard skipped (pass -WithSentinel to start it).' -ForegroundColor DarkGray
}

Write-Step 'Seeding Nacos configuration'
$containerConfig = @'
yard:
  config:
    message: "Container yard operating normally - Nacos config hot refresh is live"
    announcement: "Gate 3 closes at 22:00 for scheduled crane maintenance."
    gate-fee: 48.00
    min-clearance: 1.2
    capacity: 1200
    max-weight-kg: 34000
'@
$dispatchConfig = @'
yard:
  dispatch:
    base-fee: 220.00
    per-km: 7.50
    priority-surcharge: 120.00
    default-distance-km: 25.0
    sentinel-qps: 50
    currency: CNY
  checks:
    customs:
      enabled: true
    notifications:
      enabled: true
'@
$customsConfig = @'
yard:
  customs:
    min-clearance: 1.2
'@
$agentConfig = @'
yard:
  agent:
    max-steps: 5
    sentinel-qps: 5
    min-clearance: 1.2
    default-distance-km: 25.0
    llm:
      base-url: https://api.groq.com/openai/v1
      model: openai/gpt-oss-120b
      timeout-seconds: 15
'@
$null = Publish-NacosConfig 'yard-container-service.yaml' $containerConfig
$null = Publish-NacosConfig 'yard-dispatch-service.yaml' $dispatchConfig
$null = Publish-NacosConfig 'yard-customs-service.yaml' $customsConfig
$null = Publish-NacosConfig 'yard-ai-agent-service.yaml' $agentConfig
$auditConfig = @'
yard:
  audit:
    max-limit: 200
'@
$null = Publish-NacosConfig 'yard-audit-service.yaml' $auditConfig
$i18nConfig = @'
yard:
  i18n:
    sentinel-qps: 10
    llm:
      base-url: https://api.groq.com/openai/v1
      model: openai/gpt-oss-120b
      timeout-seconds: 10
'@
$null = Publish-NacosConfig 'yard-i18n-service.yaml' $i18nConfig
$notificationConfig = @'
yard:
  checks:
    notifications:
      enabled: true
'@
$null = Publish-NacosConfig 'yard-notification-service.yaml' $notificationConfig

# ---------------------------------------------------------------------------
# Backend services
# ---------------------------------------------------------------------------
$env:YARD_DATA_DIR = $dataDir
$authJar = ($modules | Where-Object { $_.Module -eq 'yard-auth-service' } | Select-Object -First 1).Jar
$driverJar = ($modules | Where-Object { $_.Module -eq 'yard-driver-service' } | Select-Object -First 1).Jar
$dispatchJar = ($modules | Where-Object { $_.Module -eq 'yard-dispatch-service' } | Select-Object -First 1).Jar
$billingJar = ($modules | Where-Object { $_.Module -eq 'yard-billing-service' } | Select-Object -First 1).Jar
$customsJar = ($modules | Where-Object { $_.Module -eq 'yard-customs-service' } | Select-Object -First 1).Jar
$agentJar = ($modules | Where-Object { $_.Module -eq 'yard-ai-agent-service' } | Select-Object -First 1).Jar
$auditJar = ($modules | Where-Object { $_.Module -eq 'yard-audit-service' } | Select-Object -First 1).Jar
$i18nJar = ($modules | Where-Object { $_.Module -eq 'yard-i18n-service' } | Select-Object -First 1).Jar
$notificationJar = ($modules | Where-Object { $_.Module -eq 'yard-notification-service' } | Select-Object -First 1).Jar
$gateJar = ($modules | Where-Object { $_.Module -eq 'yard-gate-service' } | Select-Object -First 1).Jar
$containerJar = ($modules | Where-Object { $_.Module -eq 'yard-container-service' } | Select-Object -First 1).Jar

try {
    Write-Step 'Starting yard-auth-service (8085)'
    Start-YardService -Key 'auth-8085' -DisplayName 'yard-auth-service' -Jar $authJar -Port 8085
    Wait-HttpHealthy 'yard-auth-service' 8085

    Write-Step 'Starting yard-container-service instance A (8080)'
    Start-YardService -Key 'container-8080' -DisplayName 'yard-container-service:8080' -Jar $containerJar -Port 8080 -ExtraArgs @('--server.port=8080')
    Wait-HttpHealthy 'yard-container-service:8080' 8080

    if ($activePorts -contains 8082) {
        Write-Step 'Starting yard-container-service instance B (8082)'
        Start-YardService -Key 'container-8082' -DisplayName 'yard-container-service:8082' -Jar $containerJar -Port 8082 -ExtraArgs @('--server.port=8082')
        Wait-HttpHealthy 'yard-container-service:8082' 8082
    }

    Write-Step 'Starting yard-driver-service (8084) and yard-dispatch-service (8083)'
    Start-YardService -Key 'driver-8084' -DisplayName 'yard-driver-service' -Jar $driverJar -Port 8084
    Start-Sleep -Seconds 2
    Start-YardService -Key 'dispatch-8083' -DisplayName 'yard-dispatch-service' -Jar $dispatchJar -Port 8083 -MaxHeapMb 256
    Start-Sleep -Seconds 2

    if ($activePorts -contains 8086) {
        Start-YardService -Key 'customs-8086' -DisplayName 'yard-customs-service' -Jar $customsJar -Port 8086
        Start-Sleep -Seconds 2
    }
    if ($activePorts -contains 8089) {
        Start-YardService -Key 'agent-8089' -DisplayName 'yard-ai-agent-service' -Jar $agentJar -Port 8089 -JvmArgs $llmProxyJvmArgs -MaxHeapMb 256
        Start-Sleep -Seconds 2
    }
    if ($activePorts -contains 8087) {
        Start-YardService -Key 'billing-8087' -DisplayName 'yard-billing-service' -Jar $billingJar -Port 8087
        Start-Sleep -Seconds 2
    }
    if ($activePorts -contains 8088) {
        Start-YardService -Key 'audit-8088' -DisplayName 'yard-audit-service' -Jar $auditJar -Port 8088
        Start-Sleep -Seconds 2
    }
    if ($activePorts -contains 8090) {
        Start-YardService -Key 'i18n-8090' -DisplayName 'yard-i18n-service' -Jar $i18nJar -Port 8090 -JvmArgs $llmProxyJvmArgs
        Start-Sleep -Seconds 2
    }
    if ($activePorts -contains 8091) {
        Start-YardService -Key 'notification-8091' -DisplayName 'yard-notification-service' -Jar $notificationJar -Port 8091
    }

    Wait-HttpHealthy 'yard-driver-service' 8084 90
    Wait-HttpHealthy 'yard-dispatch-service' 8083 90
    if ($activePorts -contains 8086) { Wait-HttpHealthy 'yard-customs-service' 8086 90 }
    if ($activePorts -contains 8089) { Wait-HttpHealthy 'yard-ai-agent-service' 8089 90 }
    if ($activePorts -contains 8087) { Wait-HttpHealthy 'yard-billing-service' 8087 90 }
    if ($activePorts -contains 8088) { Wait-HttpHealthy 'yard-audit-service' 8088 90 }
    if ($activePorts -contains 8090) { Wait-HttpHealthy 'yard-i18n-service' 8090 90 }
    if ($activePorts -contains 8091) { Wait-HttpHealthy 'yard-notification-service' 8091 90 }

    Write-Step 'Starting yard-gate-service (8081)'
    Start-YardService -Key 'gate-8081' -DisplayName 'yard-gate-service' -Jar $gateJar -Port 8081 -MaxHeapMb 256 -JvmArgs $gateJvmArgs
    Wait-HttpHealthy 'yard-gate-service' 8081 90
} catch {
    Write-Host ''
    Write-Host 'Startup failed. Recent logs:' -ForegroundColor Red
    foreach ($entry in $script:started) { Show-LogTail $entry.key }
    Write-Host ''
    Write-Host 'Stopping services started by this run...' -ForegroundColor Yellow
    foreach ($entry in $script:started) {
        Stop-Process -Id $entry.pid -Force -ErrorAction SilentlyContinue
    }
    Remove-Item $stateFile -Force -ErrorAction SilentlyContinue
    throw
}

# ---------------------------------------------------------------------------
# Frontend
# ---------------------------------------------------------------------------
if (-not $SkipFrontend) {
    Write-Step 'Starting the Vue 3 control tower (5173)'
    if (-not $nodeExe) {
        Write-Warning 'Node.js was not found; the backend is running but the frontend was skipped.'
        Write-Warning 'Install Node 18+ or set the portable Node path, then run: cd frontend; npm install; npm run dev'
    } else {
        $nodeDir = Split-Path $nodeExe -Parent
        $env:Path = $nodeDir + ';' + $env:Path
        $viteEntry = Join-Path $frontendRoot 'node_modules\vite\bin\vite.js'
        if (-not (Test-Path $viteEntry)) {
            if (-not $npmCmd) {
                throw 'npm.cmd was not found next to node.exe. Install frontend dependencies manually.'
            }
            Write-Host '  Installing frontend dependencies (first run only)...' -ForegroundColor DarkGray
            Push-Location $frontendRoot
            try {
                & $npmCmd install --no-audit --no-fund
                if ($LASTEXITCODE -ne 0) { throw 'npm install failed.' }
            } finally {
                Pop-Location
            }
        }
        $frontendProcess = Start-Process -FilePath $nodeExe `
            -ArgumentList @(('"' + $viteEntry + '"'), '--host', '127.0.0.1', '--port', '5173', '--strictPort') `
            -WorkingDirectory $frontendRoot `
            -RedirectStandardOutput (Join-Path $logDir 'frontend.out.log') `
            -RedirectStandardError (Join-Path $logDir 'frontend.err.log') `
            -WindowStyle Hidden `
            -PassThru
        $null = $script:started.Add([pscustomobject]@{
            key  = 'frontend-5173'
            name = 'yardos-control-tower'
            pid  = $frontendProcess.Id
            port = 5173
            kind = 'node'
        })
        Save-State
        Wait-Tcp 'Vite dev server' 5173 60
    }
}

# ---------------------------------------------------------------------------
# Smoke checks
# ---------------------------------------------------------------------------
Write-Step 'Smoke checks through the gateway'
$smoke = @()
try {
    $unauthorized = Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:8081/api/dashboard/summary' -TimeoutSec 5 -ErrorAction Stop
    $smoke += [pscustomobject]@{ Check = 'Gateway auth'; Result = "HTTP $($unauthorized.StatusCode) (unexpected)"; Ok = $false }
} catch {
    $statusCode = 0
    if ($_.Exception.Response) { $statusCode = [int]$_.Exception.Response.StatusCode }
    $smoke += [pscustomobject]@{ Check = 'Gateway auth'; Result = "HTTP $statusCode without token"; Ok = ($statusCode -eq 401) }
}

try {
    $loginBody = @{ username = 'operator'; password = 'yard123' } | ConvertTo-Json
    $login = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8081/api/auth/login' -ContentType 'application/json' -Body $loginBody -TimeoutSec 10
    $token = $login.data.token
    $smoke += [pscustomobject]@{ Check = 'Login via gateway'; Result = "JWT issued for $($login.data.user.displayName)"; Ok = [bool]$token }

    $headers = @{ Authorization = 'Bearer ' + $token }
    $config = Invoke-RestMethod -Uri 'http://127.0.0.1:8081/api/containers/config-message' -Headers $headers -TimeoutSec 8
    $smoke += [pscustomobject]@{ Check = 'Nacos config endpoint'; Result = $config.data; Ok = [bool]$config.data }
} catch {
    $smoke += [pscustomobject]@{ Check = 'Authenticated smoke'; Result = $_.Exception.Message; Ok = $false }
}

# The first aggregation also warms both H2 AUTO_SERVER processes, so allow a
# generous timeout for this cold call.
try {
    $dashboard = Invoke-RestMethod -Uri 'http://127.0.0.1:8081/api/dashboard/summary' -Headers $headers -TimeoutSec 45
    $total = $dashboard.data.containerStats.total
    $smoke += [pscustomobject]@{ Check = 'Dashboard aggregation'; Result = "$total containers, port $($dashboard.data.containerStats.instancePort)"; Ok = ($total -gt 0) }
} catch {
    $smoke += [pscustomobject]@{ Check = 'Dashboard aggregation'; Result = $_.Exception.Message; Ok = $false }
}

Write-Host ''
foreach ($item in $smoke) {
    $color = if ($item.Ok) { 'Green' } else { 'Yellow' }
    Write-Host ("  [{0}] {1}: {2}" -f $(if ($item.Ok) { 'ok' } else { '!!' }), $item.Check, $item.Result) -ForegroundColor $color
}

# ---------------------------------------------------------------------------
# Summary
# ---------------------------------------------------------------------------
$frontendUrl = 'http://127.0.0.1:5173'
Write-Host ''
Write-Host '  =====================================================================' -ForegroundColor DarkGray
Write-Host '   YARDOS demo stack is running' -ForegroundColor Green
Write-Host '  =====================================================================' -ForegroundColor DarkGray
Write-Host ("   Control tower   {0}" -f $frontendUrl)
Write-Host  '   Gateway         http://127.0.0.1:8081'
Write-Host  '   Auth            http://127.0.0.1:8085'
Write-Host  '   Dispatch        http://127.0.0.1:8083'
Write-Host  '   Driver          http://127.0.0.1:8084'
Write-Host  '   Container       http://127.0.0.1:8080 and :8082'
Write-Host  '   Customs         http://127.0.0.1:8086'
Write-Host  '   AI agent        http://127.0.0.1:8089'
Write-Host  '   Billing         http://127.0.0.1:8087'
Write-Host  '   Audit           http://127.0.0.1:8088'
Write-Host  '   i18n            http://127.0.0.1:8090'
Write-Host  '   Notifications   http://127.0.0.1:8091'
Write-Host  '   Nacos console   http://127.0.0.1:8848/nacos'
Write-Host ''
Write-Host  '   Demo login      operator / yard123' -ForegroundColor Cyan
Write-Host  '                   supervisor / yard123  |  admin / admin123' -ForegroundColor DarkGray
Write-Host ''
Write-Host ("   Logs            {0}" -f $logDir) -ForegroundColor DarkGray
Write-Host ("   State           {0}" -f $stateFile) -ForegroundColor DarkGray
Write-Host  '   Stop            .\stop-demo.ps1' -ForegroundColor DarkGray
Write-Host ''

if (-not $SkipFrontend -and -not $NoBrowser) {
    Start-Process $frontendUrl | Out-Null
}

