# Root entry point kept for convenience; the real script lives in scripts\.
& (Join-Path $PSScriptRoot ('scripts\' + 'stop-demo.ps1')) @args
exit $LASTEXITCODE
