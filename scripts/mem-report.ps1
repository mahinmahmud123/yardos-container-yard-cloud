<#
.SYNOPSIS
    Prints a small memory report for the YARDOS demo stack.
.DESCRIPTION
    Shows system RAM, free disk and the working set of each Java process
    started from this repository, grouped by service port. Useful on the
    8 GB demo laptop before choosing -Mode Lite, Demo or Core.
#>
$ErrorActionPreference = 'SilentlyContinue'
$repo = Split-Path $PSScriptRoot -Parent

$os = Get-CimInstance Win32_OperatingSystem
$totalRam = [math]::Round($os.TotalVisibleMemorySize / 1MB, 1)
$freeRam = [math]::Round($os.FreePhysicalMemory / 1MB, 1)
$freeDisk = [math]::Round((Get-PSDrive C).Free / 1GB, 1)

Write-Host ''
Write-Host '  YARDOS memory report' -ForegroundColor Cyan
Write-Host ('  RAM  total {0} GB / free {1} GB' -f $totalRam, $freeRam)
Write-Host ('  Disk C: free {0} GB' -f $freeDisk)
Write-Host ''

$ports = 8080..8091
$rows = foreach ($port in $ports) {
    $conn = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($conn) {
        $proc = Get-CimInstance Win32_Process -Filter ("ProcessId={0}" -f $conn.OwningProcess)
        $module = if ($proc.CommandLine -match 'yard-([a-z0-9-]+)-service') { $Matches[1] } else { 'java' }
        [pscustomobject]@{
            Port = $port
            Module = $module
            PID = $conn.OwningProcess
            'RAM MB' = [math]::Round($proc.WorkingSetSize / 1MB, 0)
        }
    }
}
if ($rows) {
    $rows | Sort-Object Port | Format-Table -AutoSize
    Write-Host ('  stack total {0} MB across {1} service(s)' -f (($rows | Measure-Object 'RAM MB' -Sum).Sum), $rows.Count) -ForegroundColor DarkGray
} else {
    Write-Host '  No YARDOS services are listening on 8080-8091.' -ForegroundColor DarkGray
}
Write-Host ''
