# Developer shortcuts. Usage: ./tools/manage-android-app.ps1 <command>   (./tools/manage-android-app.ps1 help lists them)
param([ValidateSet('build-app', 'run-tests', 'start-emulator', 'build-and-open', 'test-build-and-open', 'stop-emulator', 'show-logs', 'clean-build', 'help')][string]$Task = 'help')
$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = "$sdk\platform-tools\adb.exe"
$avd = if ($env:AVD_NAME) { $env:AVD_NAME } else { 'Android16_Phone' }
$root = Split-Path $PSScriptRoot -Parent

function Invoke-Build { & "$root\gradlew.bat" -p $root assembleDebug; if (-not $?) { throw 'build failed' } }
function Invoke-Test { & "$root\gradlew.bat" -p $root check; if (-not $?) { throw 'tests failed' } }
function Start-Emu {
    if ((& $adb devices) -match 'emulator-\d+\s+device') { return }
    Start-Process "$sdk\emulator\emulator.exe" -ArgumentList "-avd $avd -no-audio -no-boot-anim" -WindowStyle Minimized
    & $adb wait-for-device
    while ((& $adb shell getprop sys.boot_completed).Trim() -ne '1') { Start-Sleep 2 }
}
function Invoke-Run {
    Start-Emu
    & $adb install -r "$root\android\app\build\outputs\apk\debug\app-debug.apk"
    & $adb shell am start -n org.hardening.app/hardening.app.MainActivity
}

switch ($Task) {
    'build-app' { Invoke-Build }
    'run-tests' { Invoke-Test }
    'start-emulator' { Start-Emu }
    'build-and-open' { Invoke-Build; Invoke-Run }
    'test-build-and-open' { Invoke-Test; Invoke-Build; Invoke-Run }
    'stop-emulator' { & $adb emu kill }
    'show-logs' { & $adb logcat --pid=$((& $adb shell pidof org.hardening.app).Trim()) }
    'clean-build' { & "$root\gradlew.bat" -p $root clean }
    'help' { 'build-app | run-tests | start-emulator | build-and-open | test-build-and-open | stop-emulator | show-logs | clean-build' }
}
