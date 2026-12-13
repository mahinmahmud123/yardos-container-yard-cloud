# Root entry point kept for convenience; the real script lives in scripts\.
& (Join-Path $PSScriptRoot ('scripts\' + 'start-demo.ps1')) @args
exit $LASTEXITCODE
