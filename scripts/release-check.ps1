<#
.SYNOPSIS
    Release gate for the YARDOS course project.
.DESCRIPTION
    Checks the repository hygiene (gitignore, tracked secrets, docs and screens
    committed), then - unless -SkipStack is passed - stops the stack, does a
    clean Demo-mode start with -ResetData, and runs the adaptive smoke test.
    Exit code 0 means the release is good. Secret values are never printed.
#>
param(
    [switch]$SkipStack
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

$script:results = New-Object System.Collections.ArrayList
function Check([string]$Name, [bool]$Ok, [string]$Detail) {
    $null = $script:results.Add([pscustomobject]@{ Name = $Name; Ok = $Ok; Detail = $Detail })
    $label = if ($Ok) { '[ok]' } else { '[!!]' }
    $color = if ($Ok) { 'Green' } else { 'Red' }
    Write-Host ("  {0} {1,-40} {2}" -f $label, $Name, $Detail) -ForegroundColor $color
}

Write-Host 'YARDOS release check' -ForegroundColor Cyan

# --- 1. .gitignore covers build output, deps, logs and runtime state ----------
Check '.gitignore exists' (Test-Path '.gitignore') '.gitignore'
if (Test-Path '.gitignore') {
    $gi = Get-Content '.gitignore' -Raw
    foreach ($pattern in @('target', 'node_modules', 'logs', '.run', 'dist')) {
        Check "gitignore covers $pattern" ($gi -match [regex]::Escape($pattern)) $pattern
    }
}

# --- 2. no real secrets in tracked files -------------------------------------
$tracked = git ls-files
$binaryExt = @('.jar', '.png', '.jpg', '.jpeg', '.gif', '.ico', '.woff', '.woff2', '.ttf', '.class', '.zip', '.gz')
$secretHits = New-Object System.Collections.ArrayList
$dbPassword = $env:YARD_DB_PASSWORD
foreach ($file in $tracked) {
    if (-not (Test-Path $file)) { continue }
    $ext = [System.IO.Path]::GetExtension($file).ToLowerInvariant()
    if ($binaryExt -contains $ext) { continue }
    $text = Get-Content $file -Raw -ErrorAction SilentlyContinue
    if ($null -eq $text) { continue }
    if ($text -match 'sk-[A-Za-z0-9]{20,}') { $null = $secretHits.Add("$file (openai-style key)") }
    if ($text -match '-----BEGIN (RSA |EC |)PRIVATE KEY-----') { $null = $secretHits.Add("$file (private key)") }
    if ($dbPassword -and $dbPassword.Length -ge 8 -and $text.Contains($dbPassword)) {
        $null = $secretHits.Add("$file (contains the live DB password)")
    }
}
Check 'no real secrets in tracked files' ($secretHits.Count -eq 0) ("{0} hit(s)" -f $secretHits.Count)
if ($secretHits.Count -gt 0) { $secretHits | ForEach-Object { Write-Host "      $_" -ForegroundColor Red } }

# --- 3. required docs exist ---------------------------------------------------
$docs = @('README.md', 'docs/PROGRESS.md', 'docs/HANDOFF.md', 'docs/STATUS_SNAPSHOT.md',
          'docs/SLIDE_FACTS.md', 'docs/BLOCKERS.md', 'docs/MASTER_PLAN.md', 'docs/FINAL_REPORT.md')
foreach ($doc in $docs) {
    Check "doc present: $doc" (Test-Path $doc) $doc
}

# --- 4. screenshots committed -------------------------------------------------
$screens = @(git ls-files 'docs/screens/*')
$screenCount = @($screens | Where-Object { $_ -match '\.(jpe?g|png)$' }).Count
Check 'screenshots committed (>=9)' ($screenCount -ge 9) ("{0} image(s)" -f $screenCount)

# --- 5. docs/screens clean in git --------------------------------------------
$dirty = @(git status --porcelain -- docs README.md scripts | Where-Object { $_ -match '^\s*[MADRC]' })
Check 'docs and scripts committed' ($dirty.Count -eq 0) ("{0} pending" -f $dirty.Count)

# --- 6. clean Demo start + smoke ---------------------------------------------
if (-not $SkipStack) {
    Write-Host "  ... stopping any running stack" -ForegroundColor Yellow
    try { & powershell -ExecutionPolicy Bypass -File (Join-Path $root 'stop-demo.ps1') | Out-Null } catch {}
    Write-Host "  ... clean Demo start with -ResetData" -ForegroundColor Yellow
    # Start-Process with file redirection so the Vite child cannot hold our pipe open.
    $startLog = Join-Path $root 'logs\release-start.log'
    $startErr = Join-Path $root 'logs\release-start.err.log'
    $startArgs = @('-ExecutionPolicy', 'Bypass', '-File', (Join-Path $root 'start-demo.ps1'),
                   '-Database', 'mysql', '-Mode', 'Demo', '-ResetData')
    $startProc = Start-Process -FilePath 'powershell' -ArgumentList $startArgs -Wait -PassThru `
        -NoNewWindow -RedirectStandardOutput $startLog -RedirectStandardError $startErr
    $startOk = ($startProc.ExitCode -eq 0)
    Check 'Demo stack started' $startOk 'logs/release-start.log'
    Write-Host "  ... running the smoke test" -ForegroundColor Yellow
    & powershell -ExecutionPolicy Bypass -File (Join-Path $root 'scripts\smoke-test.ps1') 2>&1 | Tee-Object -FilePath (Join-Path $root 'logs\release-smoke.log') | Select-Object -Last 4
    $smokeOk = $LASTEXITCODE -eq 0
    Check 'Demo smoke test' $smokeOk 'logs/release-smoke.log'
}

# --- summary ------------------------------------------------------------------
Write-Host ''
$failed = @($script:results | Where-Object { -not $_.Ok })
if ($failed.Count -gt 0) {
    Write-Host ("  RELEASE CHECK FAILED - {0} of {1}" -f $failed.Count, $script:results.Count) -ForegroundColor Red
    exit 1
}
Write-Host ("  RELEASE CHECK PASSED - {0}/{0}" -f $script:results.Count) -ForegroundColor Green
exit 0
