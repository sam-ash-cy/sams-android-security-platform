# Developer shortcuts. Usage: ./tools/manage-android-app.ps1 <command> [-Flavor <brand>]   (help lists them)
# -Flavor is a brand id from catalogue/brands/ (default: default).
param(
    [ValidateSet('build-app', 'run-tests', 'start-emulator', 'build-and-open', 'test-build-and-open', 'stop-emulator', 'show-logs', 'clean-build', 'list-flavors', 'help')][string]$Task = 'help',
    [ValidatePattern('^[a-z][a-z0-9]{1,30}$')][string]$Flavor = 'default'
)
$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = "$sdk\platform-tools\adb.exe"
$avd = if ($env:AVD_NAME) { $env:AVD_NAME } else { 'Android16_Phone' }
$root = Split-Path $PSScriptRoot -Parent
$brandFile = Join-Path $root "catalogue\brands\$Flavor.json"
if (-not (Test-Path $brandFile)) { throw "unknown flavor '$Flavor'; see: ./tools/manage-android-app.ps1 list-flavors" }
$brand = Get-Content $brandFile -Raw | ConvertFrom-Json
$appId = 'org.hardening.app' + $(if ($brand.applicationIdSuffix) { $brand.applicationIdSuffix } else { '' })
$variant = $Flavor.Substring(0, 1).ToUpper() + $Flavor.Substring(1) + 'Debug'

function Invoke-Build { & "$root\gradlew.bat" -p $root ":android:app:assemble$variant"; if (-not $?) { throw 'build failed' } }
function Invoke-Test { & "$root\gradlew.bat" -p $root check; if (-not $?) { throw 'tests failed' } }
function Start-Emu {
    if ((& $adb devices) -match 'emulator-\d+\s+device') { return }
    Start-Process "$sdk\emulator\emulator.exe" -ArgumentList "-avd $avd -no-audio -no-boot-anim" -WindowStyle Minimized
    & $adb wait-for-device
    while ((& $adb shell getprop sys.boot_completed).Trim() -ne '1') { Start-Sleep 2 }
}
function Invoke-Run {
    Start-Emu
    & $adb install -r -d "$root\android\app\build\outputs\apk\$Flavor\debug\app-$Flavor-debug.apk"
    & $adb shell am start -n "$appId/hardening.app.MainActivity"
}

switch ($Task) {
    'build-app' { Invoke-Build }
    'run-tests' { Invoke-Test }
    'start-emulator' { Start-Emu }
    'build-and-open' { Invoke-Build; Invoke-Run }
    'test-build-and-open' { Invoke-Test; Invoke-Build; Invoke-Run }
    'stop-emulator' { & $adb emu kill }
    'show-logs' { & $adb logcat --pid=$((& $adb shell pidof $appId).Trim()) }
    'clean-build' { & "$root\gradlew.bat" -p $root clean }
    'list-flavors' { Get-ChildItem (Join-Path $root 'catalogue\brands') -Filter *.json | ForEach-Object { $_.BaseName } }
    'help' { 'build-app | run-tests | start-emulator | build-and-open | test-build-and-open | stop-emulator | show-logs | clean-build | list-flavors   [-Flavor <brand>]' }
}
