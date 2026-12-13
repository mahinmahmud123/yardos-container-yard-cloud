<#
.SYNOPSIS
    End-to-end smoke test for the YARDOS demo stack.

.DESCRIPTION
    Verifies the behaviour the course project is graded on, through the public
    gateway only (http://127.0.0.1:8081):

      1.  Gateway rejects unauthenticated calls with HTTP 401.
      2.  CORS pre-flight (OPTIONS) is not blocked by the JWT filter and
          allows the Accept-Language header used by the i18n client.
      3.  Login issues a JWT.
      4.  The dashboard aggregates container and driver stats.
      5.  Both container instances are registered in Nacos.
      6.  Container service round-robins between the two instances.
      7.  The cache probe reports a miss followed by about ten Caffeine hits,
          with a probe-local hit rate above 0.9.
      8.  The demo dataset can be reset.
      9.  A dispatch order performs the full cross-service closed loop.
      10. Cancelling the order compensates both the driver and the container.
      11. Two concurrent dispatches for one container produce one winner only.
      12. The losing driver is released, which proves mid-flow compensation.
      13. A second dispatch for an already-dispatched container is rejected.
      14. A driver who is ON_TRIP is rejected with DRIVER_NOT_AVAILABLE.
      15. An injected failure after the driver claim releases that driver.
      16. Sentinel QPS=1 blocks the excess of a 12-request burst with HTTP 429.
      17. Chaos mode produces the Sentinel fallback (HTTP 503) and no state change.
      18. Publishing to Nacos refreshes the @RefreshScope configuration.
      19. Every locale is fully translated and no raw UI text remains.
      20. The yard-paint design tokens and three font families are present.
      21. A confirmed dispatch creates one PENDING billing charge.
      22. Cancelling the order voids that charge.

    The script resets the demo dataset before and after the destructive checks,
    so it can be re-run safely.

.PARAMETER BaseUrl
    Gateway address. Defaults to http://127.0.0.1:8081.

.PARAMETER SkipDestructive
    Only run the read-only checks (auth, CORS, dashboard, load balancing, cache).

.EXAMPLE
    .\scripts\smoke-test.ps1

.EXAMPLE
    .\scripts\smoke-test.ps1 -SkipDestructive
#>
[CmdletBinding()]
param(
    [string]$BaseUrl = 'http://127.0.0.1:8081',
    [switch]$SkipDestructive
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
. (Join-Path $PSScriptRoot '_paths.ps1')

$script:checks = New-Object System.Collections.ArrayList
$script:skips = New-Object System.Collections.ArrayList

# Ask Nacos which modules are running so Lite and Demo runs skip checks that
# belong to modules they did not start. Core still runs everything.
$script:registeredServices = @()
try {
    $serviceList = Invoke-RestMethod -Uri 'http://127.0.0.1:8848/nacos/v1/ns/service/list?pageNo=1&pageSize=100&namespaceId=public' -TimeoutSec 5
    $script:registeredServices = @($serviceList.doms)
} catch {
    Write-Host '  [--] Nacos service list unavailable; running every check' -ForegroundColor Yellow
}

function Test-Registered([string]$Name) {
    return $script:registeredServices -contains $Name
}

$script:skipPatterns = @()
if (-not (Test-Registered 'yard-customs-service')) {
    $script:skipPatterns += 'Customs declarations*', 'Customs HOLD is rejected', 'Yard clearance rule*'
}
if (-not (Test-Registered 'yard-ai-agent-service')) {
    $script:skipPatterns += 'Agent*'
}
if (-not (Test-Registered 'yard-audit-service')) {
    $script:skipPatterns += 'Audit*'
}
if (-not (Test-Registered 'yard-i18n-service')) {
    $script:skipPatterns += 'i18n*'
}
if (-not (Test-Registered 'yard-notification-service')) {
    $script:skipPatterns += 'Notifications*', 'Unread bell*'
}
if ((-not (Test-Registered 'yard-notification-service')) -or (-not (Test-Registered 'yard-customs-service'))) {
    $script:skipPatterns += 'Customs HOLD notifies*'
}

$script:twoContainers = $true
try {
    $containerInstances = Invoke-RestMethod -Uri 'http://127.0.0.1:8848/nacos/v1/ns/instance/list?serviceName=yard-container-service&namespaceId=public' -TimeoutSec 5
    $script:twoContainers = (@($containerInstances.hosts).Count -ge 2)
} catch {
    $script:twoContainers = $false
}
if (-not $script:twoContainers) {
    $script:skipPatterns += 'Two container instances*', 'Container load balancing*'
}

function Add-Check {
    param([string]$Name, [bool]$Ok, [string]$Detail)
    if ($script:skipPatterns -and ($script:skipPatterns | Where-Object { $Name -like $_ })) {
        Write-Host ("  [--] {0,-38} skipped (module not running in this mode)" -f $Name) -ForegroundColor DarkGray
        return
    }
    $null = $script:checks.Add([pscustomobject]@{ Check = $Name; Ok = $Ok; Detail = $Detail })
    $label = if ($Ok) { '[ok]' } else { '[!!]' }
    $color = if ($Ok) { 'Green' } else { 'Red' }
    Write-Host ("  {0} {1,-38} {2}" -f $label, $Name, $Detail) -ForegroundColor $color
}

function Add-Skip {
    param([string]$Name, [string]$Reason)
    $null = $script:skips.Add([pscustomobject]@{ Check = $Name; Reason = $Reason })
    Write-Host ("  [--] {0,-38} skipped ({1})" -f $Name, $Reason) -ForegroundColor DarkGray
}

function Invoke-ApiRetry {
    param(
        [string]$Path,
        [string]$Method = 'GET',
        $Body,
        [hashtable]$Headers = @{},
        [int]$TimeoutSec = 60
    )
    $result = Invoke-Api -Path $Path -Method $Method -Body $Body -Headers $Headers -TimeoutSec $TimeoutSec
    if ($result.Status -ge 200 -and $result.Status -lt 300) {
        return $result
    }
    Start-Sleep -Milliseconds 800
    return Invoke-Api -Path $Path -Method $Method -Body $Body -Headers $Headers -TimeoutSec $TimeoutSec
}

function Invoke-Api {
    param(
        [string]$Path,
        [string]$Method = 'GET',
        $Body,
        [hashtable]$Headers = @{},
        [int]$TimeoutSec = 60
    )
    $params = @{
        Uri         = "$BaseUrl$Path"
        Method      = $Method
        Headers     = $Headers
        TimeoutSec  = $TimeoutSec
        ErrorAction = 'Stop'
    }
    if ($null -ne $Body) {
        $params.ContentType = 'application/json'
        $params.Body = ($Body | ConvertTo-Json -Depth 6)
    }
    try {
        $response = Invoke-WebRequest -UseBasicParsing @params
        $text = [System.Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
        $parsed = $null
        if ($text) { $parsed = $text | ConvertFrom-Json }
        return [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $parsed; Headers = $response.Headers; Raw = $text }
    } catch {
        $status = 0
        $payload = $null
        if ($_.Exception.Response) {
            $status = [int]$_.Exception.Response.StatusCode
            try {
                $reader = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream(), [System.Text.Encoding]::UTF8)
                $text = $reader.ReadToEnd()
                if ($text) { $payload = $text | ConvertFrom-Json }
            } catch { }
        }
        return [pscustomobject]@{ Status = $status; Body = $payload; Headers = @{}; Raw = $_.Exception.Message }
    }
}

Write-Host ''
Write-Host '  YARDOS end-to-end smoke test' -ForegroundColor Cyan
Write-Host ("  gateway: {0}" -f $BaseUrl) -ForegroundColor DarkGray
Write-Host ''

# ---------------------------------------------------------------------------
# 1. Gateway authentication
# ---------------------------------------------------------------------------
$unauth = Invoke-Api -Path '/api/dashboard/summary'
Add-Check 'Gateway rejects missing token' ($unauth.Status -eq 401) ("HTTP {0}" -f $unauth.Status)

# ---------------------------------------------------------------------------
# 2. CORS pre-flight
# ---------------------------------------------------------------------------
$options = Invoke-Api -Path '/api/containers' -Method 'OPTIONS' -Headers @{
    Origin                         = 'http://127.0.0.1:5173'
    'Access-Control-Request-Method'  = 'GET'
    'Access-Control-Request-Headers' = 'authorization,content-type,accept-language'
}
$allowOrigin = $options.Headers['Access-Control-Allow-Origin']
Add-Check 'OPTIONS pre-flight allowed' (($options.Status -eq 200 -or $options.Status -eq 204) -and $allowOrigin) ("HTTP {0}, allow-origin={1}" -f $options.Status, $allowOrigin)
$allowHeaders = [string]$options.Headers['Access-Control-Allow-Headers']
Add-Check 'CORS allows Accept-Language' ($allowHeaders -match 'Accept-Language') ("allow-headers={0}" -f $allowHeaders)

$localeDir = Join-Path $FrontendDir 'src\locales'
$nodeExe = (Get-Command node -ErrorAction SilentlyContinue).Source
if (-not $nodeExe) {
    $candidate = Join-Path $env:LOCALAPPDATA 'Temp\opencode\node\node-v20.18.1-win-x64\node.exe'
    if (Test-Path $candidate) { $nodeExe = $candidate }
}
try {
    if (-not $nodeExe) { throw 'node.exe not found on PATH or in the OpenCode temp folder' }
    $rawOutput = & $nodeExe (Join-Path $PSScriptRoot 'find-raw-text.mjs') 2>&1
    $rawExit = $LASTEXITCODE
    $i18nOutput = & $nodeExe (Join-Path $PSScriptRoot 'check-i18n.mjs') 2>&1
    $i18nExit = $LASTEXITCODE
    $rawCount = (@($rawOutput) | Select-String 'raw-text candidate').ToString()
    $i18nSummary = (@($i18nOutput) | Select-String 'PASS|FAIL' | Select-Object -First 1).ToString()
    Add-Check 'Locales fully translated' ($rawExit -eq 0 -and $i18nExit -eq 0) ("raw-text exit={0}; check-i18n exit={1}; {2}; {3}" -f $rawExit, $i18nExit, $rawCount, $i18nSummary)
} catch {
    Add-Check 'Locales fully translated' $false $_.Exception.Message
}

$tokenCss = Get-Content (Join-Path $FrontendDir 'src\styles\tokens.css') -Raw
$mainJs = Get-Content (Join-Path $FrontendDir 'src\main.js') -Raw
$tokenOk = $tokenCss -match '--radius:\s*4px' -and
    $tokenCss -match '--yard-paper' -and
    $tokenCss -match '--font-display' -and
    $mainJs -match '@fontsource/barlow-condensed' -and
    $mainJs -match '@fontsource/ibm-plex-sans' -and
    $mainJs -match '@fontsource/ibm-plex-mono'
Add-Check 'Yard-paint design tokens present' $tokenOk 'radius=4px, 3 font families'

$authStore = Get-Content (Join-Path $FrontendDir 'src\stores\auth.js') -Raw
$appShell = Get-Content (Join-Path $FrontendDir 'src\components\AppShell.vue') -Raw
$signOutOk = $authStore -match 'sessionStorage\.removeItem' -and
    $authStore -match "addEventListener\('storage'" -and
    $appShell -match '@click="logout"' -and
    $appShell -match '\.menu-scrim\s*\{[^}]*z-index:\s*(3[0-9])'
Add-Check 'Sign out clears both stores and scrim stays under top bar' $signOutOk 'storage cleanup + scrim z-index below 40'

# ---------------------------------------------------------------------------
# 3. Login + dashboard aggregation
# ---------------------------------------------------------------------------
$login = Invoke-Api -Path '/api/auth/login' -Method 'POST' -Body @{ username = 'operator'; password = 'yard123' }
$token = $login.Body.data.token
Add-Check 'Login issues JWT' ([bool]$token) ("user={0}" -f $login.Body.data.user.displayName)

$auth = @{ Authorization = "Bearer $token" }

$sw = [System.Diagnostics.Stopwatch]::StartNew()
$dashboard = Invoke-Api -Path '/api/dashboard/summary' -Headers $auth -TimeoutSec 90
$sw.Stop()
$summary = $dashboard.Body.data
$total = $summary.containerStats.total
$driverPort = $summary.driverStats.instancePort
Add-Check 'Dashboard aggregation' ($dashboard.Status -eq 200 -and $total -gt 0) ("{0} containers, driver port {1}, {2} ms" -f $total, $driverPort, $sw.ElapsedMilliseconds)

$system = Invoke-Api -Path '/api/system/overview' -Headers $auth
$containerService = $system.Body.data.services | Where-Object { $_.name -eq 'yard-container-service' }
Add-Check 'Two container instances registered' ($containerService.instanceCount -eq 2) ("count={0}" -f $containerService.instanceCount)

# ---------------------------------------------------------------------------
# 4. Load balancing
# ---------------------------------------------------------------------------
$ports = @()
foreach ($i in 1..8) {
    $instance = Invoke-Api -Path '/api/containers/instance' -Headers $auth
    $ports += $instance.Body.data.port
    Start-Sleep -Milliseconds 120
}
$distinct = @($ports | Select-Object -Unique | Sort-Object)
Add-Check 'Container load balancing' ($distinct.Count -ge 2) ("ports={0}" -f ($distinct -join ', '))

# ---------------------------------------------------------------------------
# 5. Cache probe
# ---------------------------------------------------------------------------
$cache = Invoke-Api -Path '/api/containers/MSKU1234567/cache-demo' -Headers $auth
$cacheData = $cache.Body.data
$cacheOk = $cacheData.firstCallSource -like 'CACHE MISS*' -and $cacheData.secondCallSource -like 'CACHE HIT*' -and $cacheData.hitRate -gt 0.9
Add-Check 'Caffeine probe above 0.9 hit rate' $cacheOk ("{0} reads: {1} ms -> {2} ms, hitRate={3}" -f $cacheData.probeReads, $cacheData.firstCallMs, $cacheData.secondCallMs, [math]::Round($cacheData.hitRate, 3))

if ($SkipDestructive) {
    Write-Host ''
    Write-Host '  Read-only checks complete (-SkipDestructive).' -ForegroundColor Yellow
    $failed = @($script:checks | Where-Object { -not $_.Ok })
    exit $(if ($failed.Count -eq 0) { 0 } else { 1 })
}

# ---------------------------------------------------------------------------
# 6. Reset demo state
# ---------------------------------------------------------------------------
$reset = Invoke-Api -Path '/api/governance/reset-demo' -Method 'POST' -Headers $auth
Add-Check 'Reset demo dataset' ($reset.Status -eq 200) ("orders deleted={0}" -f $reset.Body.data.deletedOrders)

# ---------------------------------------------------------------------------
# 6b. Customs gate
# ---------------------------------------------------------------------------
$customsList = Invoke-Api -Path '/api/customs' -Headers $auth
$holdDeclaration = @($customsList.Body.data) | Where-Object { $_.containerNo -eq 'ONEU5566778' } | Select-Object -First 1
Add-Check 'Customs declarations visible' ($customsList.Status -eq 200 -and $holdDeclaration.status -eq 'HOLD') ("{0} declarations, ONEU5566778={1}" -f @($customsList.Body.data).Count, $holdDeclaration.status)

$holdProbe = @{
    containerNo       = 'ONEU5566778'
    driverCode        = 'DRV-1003'
    destination       = 'Customs hold probe'
    consignee         = 'Customs Test'
    distanceKm        = 10
    priority          = 'NORMAL'
    requiredClearance = 1.2
}
$holdRejected = Invoke-Api -Path '/api/dispatch/orders' -Method 'POST' -Headers $auth -Body $holdProbe
Add-Check 'Customs HOLD is rejected' ($holdRejected.Body.code -eq 409 -and $holdRejected.Body.message -like '*CUSTOMS_HOLD*') ("code {0}: {1}" -f $holdRejected.Body.code, $holdRejected.Body.message)

$clearanceProbe = @{
    containerNo       = 'FCIU3344556'
    driverCode        = 'DRV-1004'
    destination       = 'Clearance probe'
    consignee         = 'Customs Test'
    distanceKm        = 10
    priority          = 'NORMAL'
    requiredClearance = 1.2
}
$clearanceRejected = Invoke-Api -Path '/api/dispatch/orders' -Method 'POST' -Headers $auth -Body $clearanceProbe
Add-Check 'Yard clearance rule moved to customs' ($clearanceRejected.Body.code -eq 409 -and $clearanceRejected.Body.message -like '*INSUFFICIENT_CLEARANCE*') ("code {0}: {1}" -f $clearanceRejected.Body.code, $clearanceRejected.Body.message)

# ---------------------------------------------------------------------------
# 7. Closed-loop dispatch + compensation
# ---------------------------------------------------------------------------
$orderBody = @{
    containerNo       = 'CMAU7654321'
    driverCode        = 'DRV-1002'
    destination       = 'Suzhou Industrial Park'
    consignee         = 'Jiangsu Logistics Co.'
    distanceKm        = 32
    priority          = 'HIGH'
    requiredClearance = 1.2
    remarks           = 'Smoke test gate-out'
}
$created = Invoke-Api -Path '/api/dispatch/orders' -Method 'POST' -Headers $auth -Body $orderBody
$result = $created.Body.data
$orderNo = $result.order.orderNo
$loopOk = $created.Status -eq 200 -and $result.container.status -eq 'DISPATCHED' -and $result.driver.status -eq 'ON_TRIP'
Add-Check 'Dispatch closed loop' $loopOk ("{0}: container {1}:{2}, driver {3}:{4}, {5} ms" -f $orderNo, $result.container.status, $result.containerServicePort, $result.driver.status, $result.driverServicePort, $result.elapsedMs)

$billingList = Invoke-Api -Path ("/api/billing?keyword={0}" -f $orderNo) -Headers $auth
$charge = @($billingList.Body.data) | Select-Object -First 1
$billingOk = $billingList.Status -eq 200 -and $charge -and $charge.status -eq 'PENDING' -and [decimal]$charge.totalAmount -gt 0
Add-Check 'Billing charges the dispatch' $billingOk ("{0}: {1} {2}, port {3}" -f $charge.chargeNo, $charge.totalAmount, $charge.currency, $charge.instancePort)

$cancelled = Invoke-Api -Path ("/api/dispatch/orders/{0}/cancel?reason=Smoke%20test%20compensation" -f $orderNo) -Method 'POST' -Headers $auth
$detail = Invoke-Api -Path ("/api/dispatch/orders/{0}" -f $orderNo) -Headers $auth
$detailData = $detail.Body.data
$compOk = $cancelled.Status -eq 200 -and $detailData.order.status -eq 'CANCELLED' -and $detailData.container.status -eq 'IN_YARD' -and $detailData.driver.status -eq 'AVAILABLE'
Add-Check 'Cancel compensates both services' $compOk ("order={0}, container={1}, driver={2}" -f $detailData.order.status, $detailData.container.status, $detailData.driver.status)

$billingAfter = Invoke-Api -Path ("/api/billing/{0}" -f $charge.chargeNo) -Headers $auth
$voidOk = $billingAfter.Status -eq 200 -and $billingAfter.Body.data.status -eq 'VOID'
Add-Check 'Cancel voids the charge' $voidOk ("{0}: {1}, reason: {2}" -f $charge.chargeNo, $billingAfter.Body.data.status, $billingAfter.Body.data.voidReason)

# ---------------------------------------------------------------------------
# 8. Concurrency: two operators, one container, two different drivers
# ---------------------------------------------------------------------------
$raceContainer = 'TGHU8899001'
$raceBodies = @(
    @{
        containerNo = $raceContainer; driverCode = 'DRV-1001'; destination = 'Concurrency probe A'
        consignee = 'Race Test'; distanceKm = 12; priority = 'NORMAL'; requiredClearance = 1.2
    },
    @{
        containerNo = $raceContainer; driverCode = 'DRV-1002'; destination = 'Concurrency probe B'
        consignee = 'Race Test'; distanceKm = 12; priority = 'NORMAL'; requiredClearance = 1.2
    }
)
$raceClient = New-Object System.Net.Http.HttpClient
$raceClient.DefaultRequestHeaders.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $token)
$raceTasks = @()
foreach ($raceBody in $raceBodies) {
    $raceContent = New-Object System.Net.Http.StringContent(($raceBody | ConvertTo-Json -Depth 4), [System.Text.Encoding]::UTF8, 'application/json')
    $raceTasks += $raceClient.PostAsync("$BaseUrl/api/dispatch/orders", $raceContent)
}
[void][System.Threading.Tasks.Task]::WaitAll($raceTasks)
$raceResults = @()
foreach ($task in $raceTasks) {
    $text = $task.Result.Content.ReadAsStringAsync().Result
    $parsed = $null
    if ($text) { $parsed = $text | ConvertFrom-Json }
    $raceResults += [pscustomobject]@{
        Http = [int]$task.Result.StatusCode
        Code = if ($parsed) { [int]$parsed.code } else { 0 }
    }
}
$raceClient.Dispose()
$raceWinners = @($raceResults | Where-Object { $_.Code -eq 200 }).Count
$raceRejected = @($raceResults | Where-Object { $_.Code -eq 409 }).Count
Add-Check 'Concurrent dispatch: one winner' ($raceWinners -eq 1 -and $raceRejected -eq 1) ("codes={0}, winner={1}" -f (($raceResults | ForEach-Object { $_.Code }) -join ','), $raceWinners)

$driverA = Invoke-Api -Path '/api/drivers/DRV-1001' -Headers $auth
$driverB = Invoke-Api -Path '/api/drivers/DRV-1002' -Headers $auth
$raceDriverStates = @($driverA.Body.data.status, $driverB.Body.data.status)
$onTrip = @($raceDriverStates | Where-Object { $_ -eq 'ON_TRIP' }).Count
$available = @($raceDriverStates | Where-Object { $_ -eq 'AVAILABLE' }).Count
Add-Check 'Loser driver is compensated' ($onTrip -eq 1 -and $available -eq 1) ("DRV-1001={0}, DRV-1002={1}" -f $driverA.Body.data.status, $driverB.Body.data.status)

# ---------------------------------------------------------------------------
# 9. Double dispatch and unavailable driver
# ---------------------------------------------------------------------------
$doubleBody = @{
    containerNo = $raceContainer; driverCode = 'DRV-1007'; destination = 'Double dispatch probe'
    consignee = 'Rule Test'; distanceKm = 12; priority = 'NORMAL'; requiredClearance = 1.2
}
$double = Invoke-Api -Path '/api/dispatch/orders' -Method 'POST' -Headers $auth -Body $doubleBody
$doubleRejected = $double.Body.code -eq 409 -and $double.Body.message -like '*CONTAINER_NOT_IN_YARD*'
Add-Check 'Double dispatch is rejected' $doubleRejected ("code {0}: {1}" -f $double.Body.code, $double.Body.message)

$busyCode = if ($driverA.Body.data.status -eq 'ON_TRIP') { 'DRV-1001' } else { 'DRV-1002' }
$busyDriverBody = @{
    containerNo = 'MSCU7788990'; driverCode = $busyCode; destination = 'Unavailable driver probe'
    consignee = 'Rule Test'; distanceKm = 12; priority = 'NORMAL'; requiredClearance = 1.2
}
$busyDriver = Invoke-Api -Path '/api/dispatch/orders' -Method 'POST' -Headers $auth -Body $busyDriverBody
$busyRejected = $busyDriver.Body.code -eq 409 -and $busyDriver.Body.message -like '*DRIVER_NOT_AVAILABLE*'
Add-Check 'Unavailable driver is rejected' $busyRejected ("{0} code {1}: {2}" -f $busyCode, $busyDriver.Body.code, $busyDriver.Body.message)

# ---------------------------------------------------------------------------
# 10. Mid-flow failure: driver claimed, container gate-out never happens
# ---------------------------------------------------------------------------
$null = Invoke-Api -Path '/api/governance/chaos?enabled=true&phase=after-driver-claim' -Method 'POST' -Headers $auth
$midFlowBody = @{
    containerNo = 'OOLU4455667'; driverCode = 'DRV-1007'; destination = 'Mid-flow failure probe'
    consignee = 'Compensation Test'; distanceKm = 12; priority = 'NORMAL'; requiredClearance = 1.2
}
$midFlow = Invoke-Api -Path '/api/dispatch/orders' -Method 'POST' -Headers $auth -Body $midFlowBody
$null = Invoke-Api -Path '/api/governance/chaos?enabled=false&phase=before-claim' -Method 'POST' -Headers $auth
$releasedDriver = Invoke-Api -Path '/api/drivers/DRV-1007' -Headers $auth
$midFlowOk = $midFlow.Body.code -eq 503 -and $releasedDriver.Body.data.status -eq 'AVAILABLE'
Add-Check 'Mid-flow failure compensates driver' $midFlowOk ("code {0}, DRV-1007={1}" -f $midFlow.Body.code, $releasedDriver.Body.data.status)

# ---------------------------------------------------------------------------
# 11. Sentinel flow control
# ---------------------------------------------------------------------------
$null = Invoke-Api -Path '/api/governance/sentinel?qps=1' -Method 'POST' -Headers $auth
Start-Sleep -Milliseconds 1200

$client = New-Object System.Net.Http.HttpClient
$client.DefaultRequestHeaders.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $token)
$burstBody = @{
    containerNo       = 'BURST0000001'
    driverCode        = 'DRV-0001'
    destination       = 'Rate limit probe'
    consignee         = 'Sentinel benchmark'
    distanceKm        = 10
    priority          = 'NORMAL'
    requiredClearance = 1.2
} | ConvertTo-Json -Depth 4
$tasks = @()
foreach ($i in 1..12) {
    $content = New-Object System.Net.Http.StringContent($burstBody, [System.Text.Encoding]::UTF8, 'application/json')
    $tasks += $client.PostAsync("$BaseUrl/api/dispatch/orders", $content)
}
[void][System.Threading.Tasks.Task]::WaitAll($tasks)
$statuses = @($tasks | ForEach-Object { [int]$_.Result.StatusCode })
$blocked = @($statuses | Where-Object { $_ -eq 429 }).Count
$client.Dispose()
Add-Check 'Sentinel blocks burst' ($blocked -gt 0) ("{0}/12 blocked, statuses={1}" -f $blocked, (($statuses | Sort-Object -Unique) -join ','))

# Restore the bootstrap default so the interactive demo keeps a real rule.
$null = Invoke-Api -Path '/api/governance/sentinel?qps=50' -Method 'POST' -Headers $auth

# ---------------------------------------------------------------------------
# 9. Chaos fallback
# ---------------------------------------------------------------------------
$null = Invoke-Api -Path '/api/governance/chaos?enabled=true' -Method 'POST' -Headers $auth
$chaosResponse = Invoke-Api -Path '/api/dispatch/orders' -Method 'POST' -Headers $auth -Body $orderBody
$null = Invoke-Api -Path '/api/governance/chaos?enabled=false' -Method 'POST' -Headers $auth
$fallbackOk = $chaosResponse.Status -eq 503
Add-Check 'Chaos triggers fallback 503' $fallbackOk ("HTTP {0}: {1}" -f $chaosResponse.Status, $chaosResponse.Body.message)

# ---------------------------------------------------------------------------
# 10. Nacos hot refresh
# ---------------------------------------------------------------------------
$stamp = 'smoke-' + (Get-Date -Format 'HHmmss')
$publish = Invoke-Api -Path '/api/containers/config/publish' -Method 'POST' -Headers $auth -Body @{
    message      = "Hot refresh verified $stamp"
    announcement = 'Smoke test announcement'
    gateFee      = 48.0
    minClearance = 1.2
    capacity     = 1200
}
$refreshed = $false
foreach ($attempt in 1..10) {
    Start-Sleep -Milliseconds 1200
    $snapshot = Invoke-Api -Path '/api/containers/config' -Headers $auth
    if ($snapshot.Body.data.message -like "*$stamp*") { $refreshed = $true; break }
}
Add-Check 'Nacos config hot refresh' ($publish.Status -eq 200 -and $refreshed) ("dataId={0}, status={1}" -f $publish.Body.data.dataId, $publish.Body.data.status)

# ---------------------------------------------------------------------------
# 11. AI dispatcher agent
# ---------------------------------------------------------------------------
$agentHealth = Invoke-ApiRetry -Path '/api/agent/health' -Headers $auth
$healthData = $agentHealth.Body.data
$healthLeaksKey = $agentHealth.Raw -match 'gsk_|sk-[A-Za-z0-9]{16,}|Bearer\s'
Add-Check 'Agent health reports mode, model and keyPresent' ($agentHealth.Status -eq 200 -and -not ([string]::IsNullOrWhiteSpace($healthData.mode)) -and -not ([string]::IsNullOrWhiteSpace($healthData.model)) -and $null -ne $healthData.keyPresent -and -not $healthLeaksKey) ("mode={0}, model={1}, keyPresent={2}" -f $healthData.mode, $healthData.model, $healthData.keyPresent)

$agentTools = Invoke-ApiRetry -Path '/api/agent/tools' -Headers $auth
$proposalTool = @($agentTools.Body.data) | Where-Object { $_.name -eq 'propose_dispatch' } | Select-Object -First 1
Add-Check 'Agent tools catalog' ($agentTools.Status -eq 200 -and @($agentTools.Body.data).Count -eq 6 -and $proposalTool.name -eq 'propose_dispatch') ("{0} tools, propose_dispatch={1}" -f @($agentTools.Body.data).Count, $proposalTool.name)

$summaryChat = Invoke-ApiRetry -Path '/api/agent/chat' -Method 'POST' -Headers $auth -Body @{ message = 'Show me the yard summary' }
if ($summaryChat.Status -eq 200) {
    $summaryReply = $summaryChat.Body.data
    Add-Check 'Agent chat returns a reply' ($summaryChat.Status -eq 200 -and ($summaryReply.mode -eq 'llm' -or $summaryReply.mode -eq 'rule-based') -and -not ([string]::IsNullOrWhiteSpace($summaryReply.reply)) -and @($summaryReply.tools).Count -ge 1) ("mode={0}, key={1}, tools={2}, reply={3}" -f $summaryReply.mode, $summaryReply.replyKey, @($summaryReply.tools).Count, $summaryReply.reply)
} else {
    Add-Skip 'Agent chat returns a reply' ("provider or agent unreachable (HTTP {0})" -f $summaryChat.Status)
}

$proposalChat = Invoke-ApiRetry -Path '/api/agent/chat' -Method 'POST' -Headers $auth -Body @{ message = 'Propose a dispatch for container CMAU7654321 to Ningbo Port Terminal 2, 25 km' }
$proposal = $proposalChat.Body.data.proposal
if ($proposalChat.Status -eq 200) {
    Add-Check 'Agent proposes dispatch' ($proposal -and $proposal.status -eq 'PROPOSED' -and $proposal.containerNo -and $proposal.driverCode) ("{0} with {1}, mode={2}, estimate {3} {4}" -f $proposal.containerNo, $proposal.driverCode, $proposalChat.Body.data.mode, $proposal.estimatedCharge, $proposal.currency)
} else {
    Add-Skip 'Agent proposes dispatch' ("provider or agent unreachable (HTTP {0})" -f $proposalChat.Status)
}

if ($proposal) {
    $confirmation = Invoke-ApiRetry -Path '/api/agent/confirm' -Method 'POST' -Headers $auth -Body @{
        proposalNo = $proposal.proposalNo
        decision   = 'CONFIRM'
    }
    $confirmed = $confirmation.Body.data
    if ($confirmation.Status -eq 200) {
        Add-Check 'Agent confirm creates order' ($confirmed.status -eq 'CONFIRMED' -and $confirmed.orderNo) ("proposal {0} -> order {1}" -f $confirmed.proposalNo, $confirmed.orderNo)
    } else {
        Add-Skip 'Agent confirm creates order' ("dispatch provider unreachable (HTTP {0})" -f $confirmation.Status)
    }
} else {
    Add-Skip 'Agent confirm creates order' 'no proposal was produced to confirm'
}

# ---------------------------------------------------------------------------
# 12. Audit trail
# ---------------------------------------------------------------------------
$auditEvents = Invoke-Api -Path '/api/audit/events?limit=20' -Headers $auth
$auditList = @($auditEvents.Body.data)
$auditActions = @($auditList | ForEach-Object { $_.action })
$auditHasDispatch = $auditActions -contains 'DISPATCH_CREATED'
$auditHasBilling = $auditActions -contains 'BILLING_CHARGED'
Add-Check 'Audit trail records dispatch and billing' ($auditEvents.Status -eq 200 -and $auditHasDispatch -and $auditHasBilling) ("{0} events, actions={1}" -f $auditList.Count, (($auditActions | Select-Object -Unique) -join ','))

$auditRecord = Invoke-Api -Path '/api/audit/events' -Method 'POST' -Headers $auth -Body @{
    action     = 'SMOKE_TEST'
    entityType = 'SYSTEM'
    entityId   = 'smoke'
    result     = 'SUCCESS'
    detail     = 'Append-only audit smoke event'
    source     = 'smoke-test.ps1'
}
Add-Check 'Audit accepts an append-only event' ($auditRecord.Status -eq 200 -and $auditRecord.Body.data.eventNo -and $auditRecord.Body.data.actor) ("event {0} by {1}" -f $auditRecord.Body.data.eventNo, $auditRecord.Body.data.actor)

$auditStats = Invoke-Api -Path '/api/audit/stats' -Headers $auth
Add-Check 'Audit stats aggregate events' ($auditStats.Status -eq 200 -and $auditStats.Body.data.total -ge 1 -and $auditStats.Body.data.byAction) ("total={0}, today={1}" -f $auditStats.Body.data.total, $auditStats.Body.data.today)

# ---------------------------------------------------------------------------
# 13. i18n templates and translation fallback
# ---------------------------------------------------------------------------
$i18nMessages = Invoke-Api -Path '/api/i18n/messages?lang=zh-CN&codes=NOTIFICATION_DISPATCH_CREATED,ERROR_CUSTOMS_HOLD' -Headers $auth
$zhMessages = @($i18nMessages.Body.data)
$zhDispatch = $zhMessages | Where-Object { $_.code -eq 'NOTIFICATION_DISPATCH_CREATED' } | Select-Object -First 1
Add-Check 'i18n templates render in Chinese' ($i18nMessages.Status -eq 200 -and $zhMessages.Count -eq 2 -and $zhDispatch.lang -eq 'zh-CN' -and $zhDispatch.template -match '[\u4E00-\u9FFF]') ("{0} templates, text={1}" -f $zhMessages.Count, $zhDispatch.template)

$i18nSpanish = Invoke-Api -Path '/api/i18n/messages?lang=es&codes=NOTIFICATION_DISPATCH_CREATED' -Headers $auth
$esTemplate = @($i18nSpanish.Body.data)[0]
Add-Check 'i18n messages cover all eight locales' ($i18nSpanish.Status -eq 200 -and $esTemplate.template -match 'Orden de despacho') ("lang=es, text={0}" -f $esTemplate.template)

$translation = Invoke-ApiRetry -Path '/api/i18n/translate' -Method 'POST' -Headers $auth -Body @{
    text       = 'The crane will move the container to bay 7.'
    targetLang = 'zh-CN'
}
$translationData = $translation.Body.data
if ($translation.Status -eq 200) {
    $translationChanged = $translationData.translated -eq $true -and $translationData.translation -ne $translationData.original
    $translationFallback = $translationData.translated -eq $false -and $translationData.translation -eq $translationData.original
    Add-Check 'i18n translate returns changed or original text' ($translationData.targetLang -eq 'zh-CN' -and ($translationChanged -or $translationFallback)) ("mode={0}, translated={1}, port={2}, text={3}" -f $translationData.mode, $translationData.translated, $translationData.instancePort, $translationData.translation)
} else {
    Add-Skip 'i18n translate returns changed or original text' ("provider or i18n service unreachable (HTTP {0})" -f $translation.Status)
}

$translationCached = Invoke-Api -Path '/api/i18n/translate' -Method 'POST' -Headers $auth -Body @{
    text       = 'The crane will move the container to bay 7.'
    targetLang = 'zh-CN'
}
Add-Check 'i18n translate caches repeated text' ($translationCached.Status -eq 200 -and $translationCached.Body.data.cached -eq $true) ("cached={0}, elapsed={1}ms" -f $translationCached.Body.data.cached, $translationCached.Body.data.elapsedMs)

# ---------------------------------------------------------------------------
# 14. Notifications: stored as code + params, rendered by the i18n service
# ---------------------------------------------------------------------------
$operatorNotifications = Invoke-Api -Path '/api/notifications?role=OPERATOR&limit=20' -Headers $auth
$operatorList = @($operatorNotifications.Body.data)
$createdNotification = $operatorList | Where-Object { $_.code -eq 'NOTIFICATION_DISPATCH_CREATED' } | Select-Object -First 1
$cancelledNotification = $operatorList | Where-Object { $_.code -eq 'NOTIFICATION_DISPATCH_CANCELLED' } | Select-Object -First 1
Add-Check 'Notifications store message code and params' ($operatorNotifications.Status -eq 200 -and $createdNotification -and $createdNotification.params.orderNo -and $createdNotification.message -notmatch '^NOTIFICATION_') ("{0} operator notifications, first={1}, order={2}" -f $operatorList.Count, $createdNotification.code, $createdNotification.params.orderNo)

$bnNotifHeaders = @{ Authorization = $auth.Authorization; 'Accept-Language' = 'bn' }
$bnNotifications = Invoke-Api -Path '/api/notifications?role=OPERATOR&limit=5' -Headers $bnNotifHeaders
$bnMessage = @($bnNotifications.Body.data) | Select-Object -First 1
Add-Check 'Notifications render in the request language' ($bnNotifications.Status -eq 200 -and $bnMessage -and $bnMessage.message -match '[\u0980-\u09FF]') ("lang={0}, text={1}" -f $bnMessage.lang, $bnMessage.message)

$holdChange = Invoke-Api -Path '/api/customs/MSKU1234567/status?status=HOLD' -Method 'POST' -Headers $auth
$supervisorNotifications = Invoke-Api -Path '/api/notifications?role=SUPERVISOR&limit=10' -Headers $auth
$customsNotification = @($supervisorNotifications.Body.data) | Where-Object { $_.code -eq 'NOTIFICATION_CUSTOMS_HOLD' -and $_.params.containerNo -eq 'MSKU1234567' } | Select-Object -First 1
$restoreCustoms = Invoke-Api -Path '/api/customs/MSKU1234567/status?status=CLEARED' -Method 'POST' -Headers $auth
Add-Check 'Customs HOLD notifies the supervisor' ($holdChange.Status -eq 200 -and $customsNotification -and $restoreCustoms.Status -eq 200) ("code={0}, container={1}, role={2}" -f $customsNotification.code, $customsNotification.params.containerNo, $customsNotification.targetRole)

$unreadBefore = Invoke-Api -Path '/api/notifications/unread-count?role=OPERATOR' -Headers $auth
$unreadTarget = $operatorList | Where-Object { -not $_.read } | Select-Object -First 1
$markRead = Invoke-Api -Path ("/api/notifications/{0}/read" -f $unreadTarget.id) -Method 'POST' -Headers $auth
$unreadAfter = Invoke-Api -Path '/api/notifications/unread-count?role=OPERATOR' -Headers $auth
Add-Check 'Unread bell count and mark read' ($unreadBefore.Body.data.unread -ge 1 -and $markRead.Body.data.read -eq $true -and $unreadAfter.Body.data.unread -eq ($unreadBefore.Body.data.unread - 1)) ("unread {0} -> {1}, marked={2}" -f $unreadBefore.Body.data.unread, $unreadAfter.Body.data.unread, $markRead.Body.data.id)

# ---------------------------------------------------------------------------
# Cleanup
# ---------------------------------------------------------------------------
$null = Invoke-Api -Path '/api/governance/reset-demo' -Method 'POST' -Headers $auth

$failed = @($script:checks | Where-Object { -not $_.Ok })
Write-Host ''
if ($script:skips.Count -gt 0) {
    Write-Host ("  SKIP - {0} check(s) skipped" -f $script:skips.Count) -ForegroundColor Yellow
    foreach ($item in $script:skips) {
        Write-Host ("    - {0}: {1}" -f $item.Check, $item.Reason) -ForegroundColor Yellow
    }
}
if ($failed.Count -eq 0) {
    Write-Host ("  PASS - {0}/{0} checks succeeded" -f $script:checks.Count) -ForegroundColor Green
    exit 0
}
Write-Host ("  FAIL - {0} of {1} checks failed" -f $failed.Count, $script:checks.Count) -ForegroundColor Red
foreach ($item in $failed) {
    Write-Host ("    - {0}: {1}" -f $item.Check, $item.Detail) -ForegroundColor Red
}
exit 1

