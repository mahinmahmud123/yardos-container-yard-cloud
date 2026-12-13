# Shared layout and toolchain discovery for YARDOS scripts.
# Layout-aware: works in the working repo (modules at the root, front-end\)
# and in the GitHub export (backend\ and frontend\).
# ASCII-only so Windows PowerShell 5.1 can parse it.

$here = $PSScriptRoot
$script:RepoRoot = if ((Split-Path $here -Leaf) -ieq 'scripts') { Split-Path $here -Parent } else { $here }
if (-not (Test-Path (Join-Path $script:RepoRoot 'pom.xml')) -and
    (Test-Path (Join-Path $script:RepoRoot 'backend\pom.xml'))) {
    $script:RepoRoot = $script:RepoRoot
}
$script:BackendDir = if (Test-Path (Join-Path $script:RepoRoot 'backend\pom.xml')) { Join-Path $script:RepoRoot 'backend' } else { $script:RepoRoot }
$script:FrontendDir = if (Test-Path (Join-Path $script:RepoRoot 'frontend\package.json')) { Join-Path $script:RepoRoot 'frontend' } else { Join-Path $script:RepoRoot 'front-end' }
$script:DocsDir = Join-Path $script:RepoRoot 'docs'
$script:ScriptsDir = Join-Path $script:RepoRoot 'scripts'
$script:MysqlService = if ($env:YARD_MYSQL_SERVICE) { $env:YARD_MYSQL_SERVICE } else { 'MySQL80' }

function Resolve-JavaExe {
    $candidates = New-Object System.Collections.ArrayList
    if ($env:JAVA_HOME) { $null = $candidates.Add((Join-Path $env:JAVA_HOME 'bin\java.exe')) }
    $command = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($command) { $null = $candidates.Add($command.Source) }
    foreach ($pattern in @(
        'C:\Program Files\Eclipse Adoptium\jdk-17*\bin\java.exe',
        'C:\Program Files\Java\jdk-17*\bin\java.exe',
        'C:\Program Files\Microsoft\jdk-17*\bin\java.exe'
    )) {
        Get-ChildItem -Path $pattern -ErrorAction SilentlyContinue | ForEach-Object { $null = $candidates.Add($_.FullName) }
    }
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path $candidate)) { return $candidate }
    }
    throw 'Java 17 was not found. Install a JDK 17, or set JAVA_HOME to its folder, then retry.'
}

function Resolve-MavenCmd {
    $candidates = New-Object System.Collections.ArrayList
    if ($env:MAVEN_HOME) { $null = $candidates.Add((Join-Path $env:MAVEN_HOME 'bin\mvn.cmd')) }
    foreach ($name in @('mvn.cmd', 'mvn')) {
        $command = Get-Command $name -ErrorAction SilentlyContinue
        if ($command) { $null = $candidates.Add($command.Source) }
    }
    foreach ($pattern in @('C:\Program Files\apache-maven-*\bin\mvn.cmd', 'C:\apache-maven-*\bin\mvn.cmd')) {
        Get-ChildItem -Path $pattern -ErrorAction SilentlyContinue | ForEach-Object { $null = $candidates.Add($_.FullName) }
    }
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path $candidate)) { return $candidate }
    }
    throw 'Maven was not found. Install Maven 3.9+, add mvn to PATH, or set MAVEN_HOME, then retry.'
}

function Resolve-NacosHome {
    $candidates = @()
    if ($env:YARD_NACOS_HOME) { $candidates += $env:YARD_NACOS_HOME }
    if ($env:NACOS_HOME) { $candidates += $env:NACOS_HOME }
    $candidates += @(
        (Join-Path $script:RepoRoot 'tools\nacos'),
        (Join-Path $script:RepoRoot 'nacos'),
        'C:\nacos'
    )
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path (Join-Path $candidate 'bin\startup.cmd'))) { return $candidate }
    }
    return $null
}

function Resolve-MysqlHome {
    $candidates = @()
    if ($env:YARD_MYSQL_HOME) { $candidates += $env:YARD_MYSQL_HOME }
    $service = Get-CimInstance Win32_Service -Filter ("Name='{0}'" -f $script:MysqlService) -ErrorAction SilentlyContinue
    if ($service -and $service.PathName) {
        $path = $service.PathName.Trim('"')
        $exe = ($path -split '"')[0]
        if ($exe -match '\.exe') { $candidates += (Split-Path $exe -Parent).TrimEnd('\') }
        if ($path -match 'basedir=([^"\s]+)') { $candidates += ($Matches[1].Trim('"')) }
    }
    $candidates += @(
        'C:\Program Files\MySQL\MySQL Server 8.4',
        'C:\Program Files\MySQL\MySQL Server 8.0'
    )
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path (Join-Path $candidate 'bin\mysqld.exe'))) { return $candidate }
    }
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path (Join-Path $candidate 'bin\mysql.exe'))) { return $candidate }
    }
    return $null
}

function Resolve-MysqlExe([string]$Name) {
    $home = Resolve-MysqlHome
    if (-not $home) {
        throw 'MySQL was not found. Start the MySQL 8.4 service (default name MySQL80, override with YARD_MYSQL_SERVICE) or set YARD_MYSQL_HOME.'
    }
    $exe = Join-Path $home ('bin\' + $Name)
    if (-not (Test-Path $exe)) { throw ('MySQL client not found at {0}. Set YARD_MYSQL_HOME to the MySQL install folder.' -f $exe) }
    return $exe
}

function Resolve-NodeExe {
    $command = Get-Command node.exe -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    if ($env:NODE_HOME -and (Test-Path (Join-Path $env:NODE_HOME 'node.exe'))) { return (Join-Path $env:NODE_HOME 'node.exe') }
    foreach ($candidate in @('C:\Program Files\nodejs\node.exe', (Join-Path $env:TEMP 'opencode\node\node-v20.18.1-win-x64\node.exe'))) {
        if (Test-Path $candidate) { return $candidate }
    }
    throw 'Node.js was not found. Install Node 18+ (node on PATH) or set NODE_HOME, then retry.'
}

function Resolve-ServiceJar([string]$Module) {
    $target = Join-Path (Join-Path $script:BackendDir $Module) 'target'
    if (-not (Test-Path $target)) { return $null }
    $jar = Get-ChildItem -Path $target -Filter '*.jar' -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -notmatch 'original' -and $_.Name -notmatch 'sources' -and $_.Name -notmatch 'javadoc' } |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if ($jar) { return $jar.FullName }
    return $null
}