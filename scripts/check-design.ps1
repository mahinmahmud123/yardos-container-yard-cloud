<#
.SYNOPSIS
    Checks the YARDOS visual design baseline.
.DESCRIPTION
    Verifies the shared tokens file, the three font families, the 4 px radius
    and the 1440 px desktop target documented in DESIGN.md. Exit 0 on success.
.EXAMPLE
    .\scripts\check-design.ps1
#>
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '_paths.ps1')

$tokens = Join-Path $FrontendDir 'src\styles\tokens.css'
$main = Join-Path $FrontendDir 'src\main.js'
$design = Join-Path $DocsDir 'DESIGN.md'
$failures = 0
function Check([string]$Name, [bool]$Ok, [string]$Detail) {
    $label = if ($Ok) { '[ok]' } else { '[!!]' }
    $color = if ($Ok) { 'Green' } else { 'Red' }
    Write-Host ('  {0} {1,-36} {2}' -f $label, $Name, $Detail) -ForegroundColor $color
    if (-not $Ok) { $script:failures++ }
}
Check 'tokens.css exists' (Test-Path $tokens) 'src/styles/tokens.css'
if (Test-Path $tokens) {
    $css = Get-Content $tokens -Raw
    Check 'radius token = 4px' ($css -match '--radius:\s*4px') '--radius: 4px'
    Check 'paper palette token' ($css -match '--yard-paper') '--yard-paper'
    Check 'display font token' ($css -match '--font-display') '--font-display'
}
if (Test-Path $main) {
    $js = Get-Content $main -Raw
    Check 'three font families imported' (($js -match 'barlow-condensed') -and ($js -match 'ibm-plex-sans') -and ($js -match 'ibm-plex-mono')) 'Barlow Condensed + IBM Plex Sans/Mono'
}
Check 'DESIGN.md documents 1440 px' ((Test-Path $design) -and ((Get-Content $design -Raw) -match '1440')) 'desktop target'
Write-Host ''
if ($failures -gt 0) { Write-Host ('  design check failed: {0} issue(s)' -f $failures) -ForegroundColor Red; exit 1 }
Write-Host '  design check PASS' -ForegroundColor Green
exit 0