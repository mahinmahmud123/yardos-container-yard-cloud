<#
.SYNOPSIS
    Minimal LLM connectivity check for the YARDOS AI services.
.DESCRIPTION
    Reads YARD_LLM_API_KEY and optional YARD_LLM_BASE_URL / YARD_LLM_MODEL and
    sends one tiny OpenAI-compatible request. Prints the HTTP status and the
    response time only; the key is never printed. Exit 0 means the endpoint
    answered, 2 means the key is not configured.
.EXAMPLE
    .\scripts\llm-test.ps1
#>
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '_paths.ps1')

$key = $env:YARD_LLM_API_KEY
if (-not $key) {
    Write-Host '  [skip] YARD_LLM_API_KEY is not set; the AI planner falls back to rule-based mode.' -ForegroundColor Yellow
    exit 2
}
$baseUrl = if ($env:YARD_LLM_BASE_URL) { $env:YARD_LLM_BASE_URL } else { 'https://api.groq.com/openai/v1' }
$model = if ($env:YARD_LLM_MODEL) { $env:YARD_LLM_MODEL } else { 'openai/gpt-oss-120b' }
$body = @{ model = $model; max_tokens = 16; messages = @(@{ role = 'user'; content = 'Reply with the word ready.' }) } | ConvertTo-Json -Depth 4
$headers = @{ Authorization = ('Bearer ' + $key); 'Content-Type' = 'application/json' }
$started = Get-Date
try {
    $response = Invoke-WebRequest -Method Post -Uri ($baseUrl.TrimEnd('/') + '/chat/completions') -Headers $headers -Body $body -TimeoutSec 30 -UseBasicParsing
    $ms = [int]((Get-Date) - $started).TotalMilliseconds
    Write-Host ('  [ok] LLM answered HTTP {0} in {1} ms (model {2})' -f $response.StatusCode, $ms, $model) -ForegroundColor Green
    exit 0
} catch {
    $status = 'no response'
    if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
    Write-Host ('  [fail] LLM request failed: HTTP {0} - {1}' -f $status, $_.Exception.Message) -ForegroundColor Red
    exit 1
}