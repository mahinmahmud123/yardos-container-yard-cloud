<#
.SYNOPSIS
    Checks that README.md is a complete bilingual document.
.DESCRIPTION
    Verifies the English-first structure, the exact Chinese marker
    "# 中文版 (Chinese Version)", equal section counts, and that both halves
    cover the required topics. Exit code 0 means the README passes.
    The script source stays ASCII-only so Windows PowerShell 5.1 can parse it.
#>
$ErrorActionPreference = 'Stop'
$readme = Join-Path (Split-Path $PSScriptRoot -Parent) 'README.md'
if (-not (Test-Path $readme)) { throw 'README.md was not found.' }

$text = Get-Content $readme -Raw -Encoding UTF8
$cnVersion = [string]([char]0x4E2D) + [char]0x6587 + [char]0x7248
$marker = "# $cnVersion (Chinese Version)"
$index = $text.IndexOf($marker)
if ($index -lt 0) { throw "README.md is missing the Chinese version marker." }

$english = $text.Substring(0, $index)
$chinese = $text.Substring($index + $marker.Length)

$englishSections = ([regex]::Matches($english, '(?m)^##\s+\S')).Count
$chineseSections = ([regex]::Matches($chinese, '(?m)^##\s+\S')).Count
if ($englishSections -lt 8) { throw "English half has only $englishSections sections; at least 8 are required." }
if ($englishSections -ne $chineseSections) {
    throw "Section mismatch: English=$englishSections, Chinese=$chineseSections."
}

$zhMode = [string]([char]0x6A21) + [char]0x5F0F
$zhTroubleshoot = [string]([char]0x6392) + [char]0x67E5
$zhLimitation = [string]([char]0x9650) + [char]0x5236
$required = @(
    @{ Name = 'start modes'; En = 'Mode'; Zh = $zhMode },
    @{ Name = 'ports'; En = '8081'; Zh = '8081' },
    @{ Name = 'LLM key'; En = 'YARD_LLM_API_KEY'; Zh = 'YARD_LLM_API_KEY' },
    @{ Name = 'MySQL'; En = 'MySQL'; Zh = 'MySQL' },
    @{ Name = 'troubleshooting'; En = 'Troubleshoot'; Zh = $zhTroubleshoot },
    @{ Name = 'known limitations'; En = 'limitation'; Zh = $zhLimitation }
)
foreach ($item in $required) {
    if ($english -notmatch [regex]::Escape($item.En)) { throw "English half does not mention $($item.Name)." }
    if ($chinese -notmatch [regex]::Escape($item.Zh)) { throw "Chinese half does not mention $($item.Name)." }
}
if ($text -match 'TODO|TBD|FIXME') { throw 'README.md still contains TODO/TBD/FIXME markers.' }

Write-Host ("PASS - bilingual README: {0} English and {1} Chinese sections, all required topics present." -f $englishSections, $chineseSections) -ForegroundColor Green
exit 0
