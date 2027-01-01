# One-click rebuild for Gemini Custom signed Release APK (uses external build dir to avoid OneDrive locks).
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$AndroidDir = Join-Path $Root "android"
$GradleBin = Join-Path $env:LOCALAPPDATA "GeminiCustomGradleCache\gradle-8.11.1\bin\gradle.bat"

if (-not (Test-Path $GradleBin)) {
    Write-Error "Gradle 8.11.1 cache not found at $GradleBin"
    exit 1
}

Set-Location $AndroidDir
& $GradleBin testDebugUnitTest assembleRelease --no-daemon

$BuildRoot = Join-Path $env:LOCALAPPDATA "GeminiCustomAndroidBuild\app\outputs\apk\release"
$ReleaseApk = Join-Path $BuildRoot "app-release.apk"
if (Test-Path $ReleaseApk) {
    $Dest = Join-Path $Root "GeminiCustom-v2.0.0-release.apk"
    Copy-Item $ReleaseApk $Dest -Force
    Write-Host "Release APK exported -> $Dest" -ForegroundColor Green
} else {
    Write-Error "Release APK not found at $ReleaseApk"
    exit 1
}
