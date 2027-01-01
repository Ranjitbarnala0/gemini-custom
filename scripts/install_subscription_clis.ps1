# Installs and launches official vendor CLIs for $0-extra-API-cost subscription access.
# Uses ONLY official documented OAuth login flows (zero cookie scraping or CDP hacks).
$ErrorActionPreference = "Stop"

Write-Host "=== Gemini Custom: Official Subscription CLI Setup ===" -ForegroundColor Cyan
Write-Host ""

if (-not (Get-Command npm -ErrorAction SilentlyContinue)) {
    Write-Error "Node.js / npm is required. Install Node.js LTS from https://nodejs.org first."
    exit 1
}

Write-Host "[1/2] Installing @google/gemini-cli (Google AI Pro / Google OAuth subscription)..." -ForegroundColor Yellow
npm install -g @google/gemini-cli

Write-Host "[2/2] Installing @openai/codex (ChatGPT Plus / Pro OAuth subscription)..." -ForegroundColor Yellow
npm install -g @openai/codex

Write-Host ""
Write-Host "Installed! Now run each login command once in this terminal to sign in with your subscriptions:" -ForegroundColor Green
Write-Host "  1) Google Subscription : gemini   (choose 'Login with Google' in browser, then /quit)"
Write-Host "  2) OpenAI Subscription : codex login"
Write-Host ""
Write-Host "After signing in, run: .\scripts\start_gateway.ps1" -ForegroundColor Cyan
