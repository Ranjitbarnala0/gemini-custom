# Starts the Gemini Custom Core Gateway bound cleanly over Tailscale + localhost.
param(
    [int]$Port = 8400
)
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$GatewayDir = Join-Path $Root "gateway"
Set-Location $GatewayDir

# Auto-detect Tailscale IPv4 for display
$TailscaleIp = $null
if (Get-Command tailscale -ErrorAction SilentlyContinue) {
    try {
        $tsOut = tailscale ip -4 2>$null
        if ($tsOut) { $TailscaleIp = ($tsOut | Select-Object -First 1).Trim() }
    } catch {}
}

$TokenFile = Join-Path $GatewayDir "data\auth_token.txt"
Write-Host "=== Starting Gemini Custom Core Gateway v2.0.0 ===" -ForegroundColor Cyan
Write-Host "Local URL     : http://127.0.0.1:$Port" -ForegroundColor Green
if ($TailscaleIp) {
    Write-Host "Tailscale URL : http://${TailscaleIp}:$Port" -ForegroundColor Green
} else {
    Write-Host "Tailscale IP  : (not detected — install/connect Tailscale for 5G remote access)" -ForegroundColor Yellow
}
if (Test-Path $TokenFile) {
    $tok = (Get-Content $TokenFile -Raw).Trim()
    Write-Host "Bearer Token  : $tok" -ForegroundColor Magenta
} else {
    Write-Host "Bearer Token  : (will be auto-generated on first boot into gateway\data\auth_token.txt)" -ForegroundColor Gray
}
Write-Host ""

$env:GATEWAY_PORT = "$Port"
uv run uvicorn app.main:app --host 0.0.0.0 --port $Port --workers 1
