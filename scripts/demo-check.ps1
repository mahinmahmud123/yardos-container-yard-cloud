<#
.SYNOPSIS
    Read-only pre-flight check for the YARDOS demo stack.
.DESCRIPTION
    Verifies MySQL80, Nacos, the services expected for the running mode, the
    gateway, an operator login, the dashboard, agent health, free RAM and free
    disk. Prints PASS/WARN/FAIL per line and a final verdict. No data is changed.
.EXAMPLE
    .\scripts\demo-check.ps1
#>
[CmdletBinding()]
param(
    [string]$BaseUrl = 'http://127.0.0.1:8081'
)

$ErrorActionPreference = 'Continue'
. (Join-Path $PSScriptRoot '_paths.ps1')
$script:fails = 0
$script:warns = 0
$lines = New-Object System.Collections.ArrayList

function Line([string]$state, [string]$name, [string]$evidence) {
    if ($state -eq 'FAIL') { $script:fails++ }
    if ($state -eq 'WARN') { $script:warns++ }
    $colour = switch ($state) { 'PASS' { 'Green' } 'WARN' { 'Yellow' } default { 'Red' } }
    Write-Host ("  {0}  {1} - {2}" -f $state.PadRight(4), $name, $evidence) -ForegroundColor $colour
}

function Http-Status([string]$url, [hashtable]$headers = @{}) {
    try {
        $r = Invoke-WebRequest -Uri $url -Headers $headers -UseBasicParsing -TimeoutSec 4
        return [int]$r.StatusCode
    } catch {
        if ($_.Exception.Response) { return [int]$_.Exception.Response.StatusCode }
        return 0
    }
}

function Port([int]$p) { [bool](Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) }

$modePorts = @{
    Lite = @(8081, 8085, 8080, 8084, 8083, 8087)
    Demo = @(8081, 8085, 8080, 8084, 8083, 8087, 8086, 8089, 8090)
    Core = @(8081, 8085, 8080, 8082, 8084, 8083, 8087, 8086, 8089, 8090, 8088, 8091)
}
$names = @{
    8080 = 'container-a'; 8081 = 'gateway'; 8082 = 'container-b'; 8083 = 'dispatch'
    8084 = 'driver'; 8085 = 'auth'; 8086 = 'customs'; 8087 = 'billing'
    8088 = 'audit'; 8089 = 'agent'; 8090 = 'i18n'; 8091 = 'notification'
}
$mode = if ((Port 8091) -and (Port 8088) -and (Port 8082)) { 'Core' }
        elseif ((Port 8089) -and (Port 8090) -and (Port 8086)) { 'Demo' }
        else { 'Lite' }
$expected = $modePorts[$mode]
$started = Get-Date

$mysql = Get-Service -Name $MysqlService -ErrorAction SilentlyContinue
Line $(if ($mysql -and $mysql.Status -eq 'Running') { 'PASS' } else { 'FAIL' }) ( + ' service') $(if ($mysql) { $mysql.Status } else { 'missing' })

$nacos = Http-Status 'http://127.0.0.1:8848/nacos/v1/console/health/liveness'
Line $(if ($nacos -eq 200) { 'PASS' } else { 'FAIL' }) 'Nacos health' "http $nacos"

foreach ($port in $expected) {
    $health = Http-Status ("http://127.0.0.1:{0}/actuator/health" -f $port)
    $ok = $health -eq 200
    Line $(if ($ok) { 'PASS' } else { 'FAIL' }) ("service {0} ({1})" -f $names[$port], $port) $(if ($ok) { 'UP' } else { "http $health" })
}

$gateway = Http-Status ($BaseUrl + '/actuator/health')
Line $(if ($gateway -eq 200) { 'PASS' } else { 'FAIL' }) 'Gateway health' "http $gateway"

$token = $null
try {
    $login = Invoke-RestMethod -Uri ($BaseUrl + '/api/auth/login') -Method Post -ContentType 'application/json' -Body (@{ username = 'operator'; password = 'yard123' } | ConvertTo-Json) -TimeoutSec 5
    $token = $login.data.token
} catch { }
Line $(if ($token) { 'PASS' } else { 'FAIL' }) 'Operator login' $(if ($token) { 'token issued' } else { 'no token' })

$auth = @{ Authorization = "Bearer $token" }
$dashboard = Http-Status ($BaseUrl + '/api/dashboard/summary') $auth
Line $(if ($dashboard -eq 200) { 'PASS' } else { 'FAIL' }) 'Dashboard summary' "http $dashboard"

try {
    $probe = Measure-Command { $agent = Invoke-RestMethod -Uri ($BaseUrl + '/api/agent/health') -Headers $auth -TimeoutSec 5 }
    $agentMode = $agent.data.mode
    $agentModel = $agent.data.model
    $ms = [math]::Round($probe.TotalMilliseconds)
    if ($agentMode -eq 'llm') {
        Line 'PASS' 'Agent health' ("{0}, {1}, {2} ms" -f $agentMode, $agentModel, $ms)
    } else {
        Line 'WARN' 'Agent health' ("rule-based, {0}, {1} ms" -f $agentModel, $ms)
    }
} catch {
    Line 'FAIL' 'Agent health' 'unreachable'
}

$ram = [math]::Round((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory / 1024)
Line $(if ($ram -ge 1229) { 'PASS' } else { 'FAIL' }) 'Free RAM' ("{0} MB (needs 1229)" -f $ram)

$disk = [math]::Round((Get-PSDrive -Name C).Free / 1GB, 1)
Line $(if ($disk -ge 5) { 'PASS' } else { 'FAIL' }) 'Free disk C:' ("{0} GB (needs 5)" -f $disk)

$elapsed = [math]::Round(((Get-Date) - $started).TotalSeconds, 1)
Write-Host ''
if ($script:fails -gt 0) {
    Write-Host ("NOT READY: {0} FAIL, {1} WARN (mode {2}, {3} s)" -f $script:fails, $script:warns, $mode, $elapsed) -ForegroundColor Red
    exit 1
}
Write-Host ("READY TO RECORD (mode {0}, {1} WARN, {2} s)" -f $mode, $script:warns, $elapsed) -ForegroundColor Green
exit 0
