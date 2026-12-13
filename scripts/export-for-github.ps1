<#
.SYNOPSIS
    Builds the clean GitHub export of YARDOS in C:\yardos-github.
.DESCRIPTION
    Idempotent: the target folder is recreated on every run. Copies the backend
    modules, the Vue app, the SQL scripts, the scripts and the documents, writes
    .gitignore / .gitattributes / .env.example, and fails when the secret scan
    finds a credential. Never touches the working repository's git history.
.EXAMPLE
    .\scripts\export-for-github.ps1
.EXAMPLE
    .\scripts\export-for-github.ps1 -Target C:\temp\yardos-check
#>
[CmdletBinding()]
param(
    [string]$Target = 'C:\yardos-github'
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '_paths.ps1')

$source = $RepoRoot
$Target = [System.IO.Path]::GetFullPath($Target)
if ($Target.TrimEnd('\') -eq $source.TrimEnd('\') -or $Target.StartsWith($source.TrimEnd('\') + '\')) {
    throw "Refusing to export into the working repository ({0}). Choose a separate folder such as C:\yardos-github." -f $Target
}

Write-Host ''
Write-Host '  YARDOS GitHub export' -ForegroundColor Cyan
Write-Host ('  source {0}' -f $source)
Write-Host ('  target {0}' -f $Target)

if (Test-Path $Target) {
    Write-Host '  removing the previous export...' -ForegroundColor DarkGray
    Remove-Item -Path $Target -Recurse -Force
}
$null = New-Item -ItemType Directory -Path $Target

function New-Dir([string]$Path) {
    if (-not (Test-Path $Path)) { $null = New-Item -ItemType Directory -Path $Path -Force }
}
function Copy-FileSafe([string]$From, [string]$To) {
    New-Dir (Split-Path $To -Parent)
    Copy-Item -Path $From -Destination $To -Force
}
$script:copied = New-Object System.Collections.ArrayList

# ---------------------------------------------------------------------------
# backend\ - root pom and every Maven module (sources and pom only)
# ---------------------------------------------------------------------------
Write-Host '  backend (pom + yard-* modules)...' -ForegroundColor DarkGray
$backend = Join-Path $Target 'backend'
New-Dir $backend
Copy-FileSafe (Join-Path $source 'pom.xml') (Join-Path $backend 'pom.xml')
$moduleDirs = @(Get-ChildItem -Path $source -Directory -Filter 'yard-*' |
    Where-Object { Test-Path (Join-Path $_.FullName 'pom.xml') })
if (-not $moduleDirs) { throw 'No yard-* Maven modules were found at the repository root.' }
foreach ($module in $moduleDirs) {
    $dest = Join-Path $backend $module.Name
    New-Dir $dest
    Copy-FileSafe (Join-Path $module.FullName 'pom.xml') (Join-Path $dest 'pom.xml')
    if (Test-Path (Join-Path $module.FullName 'src')) {
        Copy-Item -Path (Join-Path $module.FullName 'src') -Destination $dest -Recurse -Force
    }
}

# ---------------------------------------------------------------------------
# frontend\ - the Vue 3 control tower without node_modules or build output
# ---------------------------------------------------------------------------
Write-Host '  frontend (Vue app)...' -ForegroundColor DarkGray
$frontend = Join-Path $Target 'frontend'
New-Dir $frontend
foreach ($entry in @('index.html', 'package.json', 'package-lock.json', 'vite.config.js')) {
    $from = Join-Path $FrontendDir $entry
    if (Test-Path $from) { Copy-FileSafe $from (Join-Path $frontend $entry) }
}
foreach ($dirName in @('src', 'public')) {
    $from = Join-Path $FrontendDir $dirName
    if (Test-Path $from) { Copy-Item -Path $from -Destination $frontend -Recurse -Force }
}

# ---------------------------------------------------------------------------
# sql\ - databases, per-service schema and seed files
# ---------------------------------------------------------------------------
Write-Host '  sql (databases + per-service schemas)...' -ForegroundColor DarkGray
$sqlDir = Join-Path $Target 'sql'
New-Dir $sqlDir
$schemas = @(
    'yard_auth', 'yard_container', 'yard_driver', 'yard_dispatch', 'yard_customs',
    'yard_billing', 'yard_audit', 'yard_agent', 'yard_i18n', 'yard_notification'
)
$db = New-Object System.Collections.ArrayList
$null = $db.Add('-- YARDOS databases for MySQL 8.4 (utf8mb4).')
$null = $db.Add('-- Run as a MySQL administrator: mysql -u root -p < sql\00-create-databases.sql')
$null = $db.Add('-- The application user below uses the placeholder CHANGE_ME; change it before a real deployment.')
$null = $db.Add('')
foreach ($schema in $schemas) {
    $null = $db.Add(('CREATE DATABASE IF NOT EXISTS `{0}` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;' -f $schema))
}
$null = $db.Add('')
$null = $db.Add("CREATE USER IF NOT EXISTS 'yard_app'@'%' IDENTIFIED BY 'CHANGE_ME';")
$null = $db.Add("ALTER USER 'yard_app'@'%' IDENTIFIED BY 'CHANGE_ME';")
foreach ($schema in $schemas) {
    $null = $db.Add(("GRANT ALL PRIVILEGES ON ``{0}``.* TO 'yard_app'@'%';" -f $schema))
}
$null = $db.Add('FLUSH PRIVILEGES;')
$null = $db.Add('')
Set-Content -Path (Join-Path $sqlDir '00-create-databases.sql') -Value ($db -join "`r`n") -Encoding UTF8

$serviceFolders = [ordered]@{
    '01-auth'         = 'yard-auth-service'
    '02-container'    = 'yard-container-service'
    '03-driver'       = 'yard-driver-service'
    '04-dispatch'     = 'yard-dispatch-service'
    '05-customs'      = 'yard-customs-service'
    '06-billing'      = 'yard-billing-service'
    '07-audit'        = 'yard-audit-service'
    '08-agent'        = 'yard-ai-agent-service'
    '09-i18n'         = 'yard-i18n-service'
    '10-notification' = 'yard-notification-service'
}
$copiedSql = 0
foreach ($key in $serviceFolders.Keys) {
    $module = $serviceFolders[$key]
    $dbSource = Join-Path (Join-Path $source $module) 'src\main\resources\db'
    if (-not (Test-Path $dbSource)) { continue }
    $folder = Join-Path $sqlDir $key
    New-Dir $folder
    foreach ($file in @(Get-ChildItem -Path $dbSource -Filter '*.sql' -File | Sort-Object Name)) {
        Copy-FileSafe $file.FullName (Join-Path $folder $file.Name)
        $copiedSql++
    }
}

$sqlReadme = @'
# SQL folder

The ten schemas are created by `00-create-databases.sql`. Each numbered folder
contains the schema and the seed data copied from that service's
`src/main/resources/db` folder (`*-schema.sql` is H2 compatible,
`*-schema-mysql.sql` is the MySQL variant).

## Do I need to import by hand?

No. Each Spring Boot service runs its own schema and seed script at start-up
(`spring.sql.init`), so the tables and the demo rows appear automatically the
first time the service connects. Manual import is only useful when you want to
inspect or pre-create the empty databases.

## Manual import

1. Create the databases and the application user:

   ```powershell
   mysql -u root -p < sql\00-create-databases.sql
   ```

   Change `CHANGE_ME` in that file, or run
   `ALTER USER 'yard_app'@'%' IDENTIFIED BY '<your password>';`
   and set the same value in `YARD_DB_PASSWORD`.

2. Optional: import one service schema by hand, for example

   ```powershell
   mysql -u yard_app -p yard_container < sql\02-container\container-schema-mysql.sql
   mysql -u yard_app -p yard_container < sql\02-container\container-data.sql
   ```

3. Start the stack with `.\scripts\start-demo.ps1 -Mode Lite` (or `Demo` / `Core`).

The services create their own tables, so importing twice is safe: the scripts
use `CREATE TABLE IF NOT EXISTS` and idempotent seed statements.
'@
Set-Content -Path (Join-Path $sqlDir 'README.md') -Value $sqlReadme -Encoding UTF8

# ---------------------------------------------------------------------------
# scripts\ - every helper script, plus the root entry points
# ---------------------------------------------------------------------------
Write-Host '  scripts...' -ForegroundColor DarkGray
$scriptsTarget = Join-Path $Target 'scripts'
New-Dir $scriptsTarget
foreach ($file in @(Get-ChildItem -Path (Join-Path $source 'scripts') -File)) {
    if ($file.Extension -ieq '.sql') { continue }
    Copy-FileSafe $file.FullName (Join-Path $scriptsTarget $file.Name)
}
foreach ($entry in @('start-demo.ps1', 'stop-demo.ps1')) {
    $from = Join-Path $source $entry
    if (Test-Path $from) { Copy-FileSafe $from (Join-Path $scriptsTarget $entry) }
}
$wrapper = @'
# Root entry point kept for convenience; the real script lives in scripts\.
& (Join-Path $PSScriptRoot ('scripts\' + '{0}')) @args
exit $LASTEXITCODE
'@
foreach ($entry in @('start-demo.ps1', 'stop-demo.ps1')) {
    Set-Content -Path (Join-Path $Target $entry) -Value ($wrapper -f $entry) -Encoding ASCII
}
Copy-FileSafe (Join-Path $source 'scripts\init-mysql.sql') (Join-Path $sqlDir 'init-mysql.sql')

# ---------------------------------------------------------------------------
# docs\ - the public documents, screenshots and an empty deliverables folder
# ---------------------------------------------------------------------------
Write-Host '  docs (documents + screenshots)...' -ForegroundColor DarkGray
$docsTarget = Join-Path $Target 'docs'
New-Dir $docsTarget
$docsFiles = @(
    'DESIGN.md', 'REFERENCE_IDEAS.md', 'i18n-glossary.md', 'STATUS_SNAPSHOT.md',
    'FINAL_REPORT.md', 'review-bn.csv', 'review-zh.csv'
)
foreach ($name in $docsFiles) {
    $from = Join-Path $source ('docs\' + $name)
    if (Test-Path $from) { Copy-FileSafe $from (Join-Path $docsTarget $name) }
}
$screensFrom = Join-Path $source 'docs\screens'
$screensTo = Join-Path $docsTarget 'screens'
New-Dir $screensTo
if (Test-Path $screensFrom) {
    foreach ($png in @(Get-ChildItem -Path $screensFrom -Filter '*.png' -File)) {
        Copy-FileSafe $png.FullName (Join-Path $screensTo $png.Name)
    }
}
New-Dir (Join-Path $docsTarget 'deliverables')
Set-Content -Path (Join-Path $docsTarget 'deliverables\.gitkeep') -Value '' -Encoding ASCII

# README.md
$readmeSource = Join-Path $source 'docs\README.github.md'
if (-not (Test-Path $readmeSource)) { throw 'docs\README.github.md is missing; it is the source of the exported README.md.' }
Copy-FileSafe $readmeSource (Join-Path $Target 'README.md')

# ---------------------------------------------------------------------------
# Repository meta files
# ---------------------------------------------------------------------------
$gitignore = @'
target/
node_modules/
dist/
logs/
.run/
data/
*.jar
.env
*.zip
'@
Set-Content -Path (Join-Path $Target '.gitignore') -Value $gitignore -Encoding ASCII

$gitattributes = @'
* text=auto
*.ps1 text eol=crlf
*.cmd text eol=crlf
*.sh text eol=lf
'@
Set-Content -Path (Join-Path $Target '.gitattributes') -Value $gitattributes -Encoding ASCII

$envExample = @'
# Copy the variable names you need into your Windows environment (or a local
# .env file that is never committed). Values below are placeholders.
YARD_DB_USER=yard_app
YARD_DB_PASSWORD=CHANGE_ME
YARD_JWT_SECRET=CHANGE_ME_AT_LEAST_32_CHARACTERS
YARD_LLM_API_KEY=CHANGE_ME
YARD_LLM_BASE_URL=https://api.groq.com/openai/v1
YARD_LLM_MODEL=openai/gpt-oss-120b
YARD_NACOS_HOME=C:\path\to\nacos
YARD_MYSQL_SERVICE=MySQL80
YARD_MYSQL_HOME=C:\path\to\MySQL Server 8.4
YARD_MYSQL_DATA=C:\path\to\mysql-data
HTTP_PROXY=http://127.0.0.1:7897
HTTPS_PROXY=http://127.0.0.1:7897
'@
Set-Content -Path (Join-Path $Target '.env.example') -Value $envExample -Encoding ASCII

# ---------------------------------------------------------------------------
# Secret scan (counts only, never values)
# ---------------------------------------------------------------------------
Write-Host '  secret scan...' -ForegroundColor DarkGray
$textExtensions = @('.java', '.js', '.mjs', '.vue', '.json', '.yml', '.yaml', '.properties',
    '.xml', '.md', '.ps1', '.sql', '.html', '.css', '.txt', '.example', '.gitignore', '.gitattributes', '')
$patterns = @(
    'gsk_[A-Za-z0-9]{20,}',
    'sk-[A-Za-z0-9]{20,}',
    'AIza[0-9A-Za-z_\-]{30,}',
    'ghp_[A-Za-z0-9]{30,}',
    'github_pat_[A-Za-z0-9_]{30,}',
    'Bearer\s+[A-Za-z0-9\-\._~\+/]{20,}',
    'BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY',
    '://[^/\s:@]+:[^/@\s]+@'
)
$assignment = '(?i)\b(password|passwd|secret|api[_-]?key|apikey|token)\b\s*[:=]\s*[''"]([^''"\s]{4,})[''"]'
$allowedValues = @('yard123', 'admin123', 'CHANGE_ME', 'demo', 'demo-only', '${YARD_DB_PASSWORD}', '${YARD_LLM_API_KEY}')
$envNames = @('YARD_DB_PASSWORD', 'YARD_JWT_SECRET', 'YARD_LLM_API_KEY')
$envValues = @()
foreach ($name in $envNames) {
    foreach ($scope in @('Process', 'User', 'Machine')) {
        $value = [Environment]::GetEnvironmentVariable($name, $scope)
        if ($value -and $value.Length -ge 6) { $envValues += $value }
    }
}
$hits = 0
$scanned = 0
$envFiles = @(Get-ChildItem -Path $Target -Recurse -File -Force |
    Where-Object { $_.Name -eq '.env' -or $_.Name -like '.env.*' } |
    Where-Object { $_.Name -ne '.env.example' })
$hits += $envFiles.Count
foreach ($file in @(Get-ChildItem -Path $Target -Recurse -File -Force)) {
    $ext = $file.Extension.ToLowerInvariant()
    if ($textExtensions -notcontains $ext -and $ext -ne '') { continue }
    $text = Get-Content -Path $file.FullName -Raw -ErrorAction SilentlyContinue
    if ($null -eq $text) { continue }
    $scanned++
    foreach ($pattern in $patterns) {
        if ($text -match $pattern) {
            $hits++
            Write-Host ('    [scan] {0} matched {1}' -f $file.FullName.Replace($Target, ''), $pattern) -ForegroundColor Yellow
        }
    }
    foreach ($match in [regex]::Matches($text, $assignment)) {
        $value = $match.Groups[2].Value
        if ($allowedValues -contains $value) { continue }
        if ($value -match '^\$|<|>|\{|%') { continue }
        $hits++
        Write-Host ('    [scan] {0} literal {1} assignment' -f $file.FullName.Replace($Target, ''), $match.Groups[1].Value) -ForegroundColor Yellow
    }
    foreach ($value in $envValues) {
        if ($text.Contains($value)) {
            $hits++
            Write-Host ('    [scan] {0} contains a real environment value' -f $file.FullName.Replace($Target, '')) -ForegroundColor Yellow
        }
    }
}

# ---------------------------------------------------------------------------
# Size report and 10 MB guard
# ---------------------------------------------------------------------------
$files = @(Get-ChildItem -Path $Target -Recurse -File -Force)
$totalBytes = ($files | Measure-Object -Property Length -Sum).Sum
$big = @($files | Where-Object { $_.Length -gt 10MB })
$sizeMb = [math]::Round($totalBytes / 1MB, 1)
Write-Host ''
Write-Host ('  files: {0}' -f $files.Count)
Write-Host ('  size : {0} MB' -f $sizeMb)
Write-Host ('  sql files copied: {0}' -f $copiedSql)
Write-Host '  largest files:'
$files | Sort-Object Length -Descending | Select-Object -First 5 | ForEach-Object {
    Write-Host ('    {0,8:N1} MB  {1}' -f ($_.Length / 1MB), $_.FullName.Replace($Target, ''))
}
if ($big.Count -gt 0) {
    Write-Host '  files over 10 MB (must be removed before publishing):' -ForegroundColor Yellow
    $big | ForEach-Object { Write-Host ('    {0}' -f $_.FullName.Replace($Target, '')) }
}

Write-Host ''
if ($hits -gt 0) {
    Write-Host ('  SECRET SCAN FAILED: {0} hit(s) across {1} text files. Values are never printed.' -f $hits, $scanned) -ForegroundColor Red
    exit 1
}
Write-Host ('  secret scan: 0 hits across {0} text files' -f $scanned) -ForegroundColor Green
Write-Host ('  export ready: {0}' -f $Target) -ForegroundColor Green
exit 0
