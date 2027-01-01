# One-command release publisher for Gemini Custom Android + GitHub OTA updates.
param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern("^\d+\.\d+\.\d+$")]
    [string]$Version,

    [string]$Notes = "Gemini Custom v$Version release",

    [switch]$UpdateGradleVersion,

    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$AndroidDir = Join-Path $Root "android"
$GradleFile = Join-Path $AndroidDir "app\build.gradle.kts"
$GradleBin = Join-Path $env:LOCALAPPDATA "GeminiCustomGradleCache\gradle-8.11.1\bin\gradle.bat"
$ApkDest = Join-Path $Root "GeminiCustom-v$Version-release.apk"
$Tag = "v$Version"
$Repo = "Ranjitbarnala0/gemini-custom"

# Compute monotonic versionCode (e.g. 2.1.0 -> 210, 2.1.1 -> 211)
$Parts = $Version.Split(".")
$VersionCode = ([int]$Parts[0] * 100) + ([int]$Parts[1] * 10) + [int]$Parts[2]

Write-Host "=== Gemini Custom Publisher: $Tag (versionCode=$VersionCode) ===" -ForegroundColor Cyan

if ($UpdateGradleVersion -and (Test-Path $GradleFile)) {
    Write-Host "[1/5] Updating versionCode/versionName in app/build.gradle.kts..." -ForegroundColor Yellow
    $gradleContent = Get-Content $GradleFile -Raw
    $gradleContent = $gradleContent -replace 'versionCode\s*=\s*\d+', "versionCode = $VersionCode"
    $gradleContent = $gradleContent -replace 'versionName\s*=\s*"[^"]+"', "versionName = `"$Version`""
    Set-Content -Path $GradleFile -Value $gradleContent -NoNewline -Encoding UTF8
} else {
    Write-Host "[1/5] Skipping app/build.gradle.kts version rewrite (pass -UpdateGradleVersion to auto-bump)." -ForegroundColor Gray
}

if (-not $SkipBuild) {
    if (-not (Test-Path $GradleBin)) {
        Write-Error "Gradle 8.11.1 cache not found at $GradleBin"
        exit 1
    }
    Write-Host "[2/5] Running unit tests and building release APK..." -ForegroundColor Yellow
    Push-Location $AndroidDir
    try {
        & $GradleBin testDebugUnitTest assembleRelease --no-daemon
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle build failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }

    $BuildRoot = Join-Path $env:LOCALAPPDATA "GeminiCustomAndroidBuild\app\outputs\apk\release"
    $ReleaseApk = Join-Path $BuildRoot "app-release.apk"
    if (-not (Test-Path $ReleaseApk)) {
        $ReleaseApk = Join-Path $AndroidDir "app\build\outputs\apk\release\app-release.apk"
    }
    if (-not (Test-Path $ReleaseApk)) {
        Write-Error "Release APK not found after build."
        exit 1
    }
    Copy-Item $ReleaseApk $ApkDest -Force
    Write-Host "[3/5] Exported release APK -> $ApkDest" -ForegroundColor Green
} else {
    Write-Host "[2-3/5] Skipping build (-SkipBuild)." -ForegroundColor Gray
    if (-not (Test-Path $ApkDest)) {
        Write-Error "Expected APK not found at $ApkDest"
        exit 1
    }
}

Write-Host "[4/5] Committing and pushing to origin main..." -ForegroundColor Yellow
Push-Location $Root
try {
    if (Test-Path (Join-Path $Root ".git")) {
        git add -A
        git status --porcelain | Out-Null
        $dirty = git status --porcelain
        if ($dirty) {
            git commit -m "release: $Tag"
        }
        git tag -f $Tag
        git push origin main
        git push origin $Tag --force
    } else {
        Write-Warning "Workspace root is not yet a git repository — skipping git commit/push."
    }
} finally {
    Pop-Location
}

Write-Host "[5/5] Creating GitHub release $Tag on $Repo..." -ForegroundColor Yellow
if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    Write-Error "GitHub CLI (gh) is required to publish releases."
    exit 1
}

gh release create $Tag $ApkDest --repo $Repo --title "Gemini Custom $Tag" --notes $Notes
if ($LASTEXITCODE -ne 0) {
    Write-Error "gh release create failed with exit code $LASTEXITCODE"
    exit 1
}

Write-Host "Published $Tag successfully!" -ForegroundColor Green
