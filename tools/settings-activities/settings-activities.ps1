<#
.SYNOPSIS
  Lists the Settings activities a deep link can reach, and checks catalogue deep links (ADR 0011). ADB only, read-only.

.DESCRIPTION
  list    Parse `dumpsys package <pkg>` and print each activity with an intent filter and its actions.
          -Filter narrows by regex on component or action, e.g. 'security|lock|theft|autoblock'.
  verify  For each `intent` control in a catalogue file, ask the device whether the component
          (or action) resolves, using `cmd package resolve-activity`. Nothing is launched.

.EXAMPLE
  ./tools/settings-activities/settings-activities.ps1 list -Filter 'security|lock'
  ./tools/settings-activities/settings-activities.ps1 verify
#>
param(
    [Parameter(Position = 0)][ValidateSet('list', 'verify')][string]$Mode = 'list',
    [ValidatePattern('^[A-Za-z0-9._]{1,100}$')][string[]]$Package = @('com.android.settings'),
    [string]$Filter = '.',
    [string]$Catalogue = (Join-Path (Split-Path $PSScriptRoot -Parent | Split-Path -Parent) 'catalogue\controls\samsung-protections.json'),
    [ValidatePattern('^[A-Za-z0-9.:_-]{1,64}$')][string]$Serial
)
$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { $adb = 'adb' }
$componentPattern = '^[A-Za-z0-9._]+/[A-Za-z0-9._$]+$'
$actionPattern = '^[A-Za-z0-9._]+$'

function Invoke-Adb([string[]]$AdbArgs) {
    $all = @(); if ($Serial) { $all += '-s', $Serial }; $all += $AdbArgs
    $out = & $adb @all
    if ($LASTEXITCODE -ne 0) { throw "adb $($AdbArgs -join ' ') failed (is one device connected with USB debugging on?)" }
    $out
}

function Get-SettingsActivities([string]$Pkg) {
    $lines = Invoke-Adb 'shell', 'dumpsys', 'package', $Pkg
    $map = @{}; $inTable = $false; $current = $null
    foreach ($l in $lines) {
        if ($l -match '^Activity Resolver Table:') { $inTable = $true; continue }
        if ($inTable -and $l -match '^\S') { break }          # next top-level section
        if (-not $inTable) { continue }
        if ($l -match '^\s+[0-9a-f]+\s+(\S+/\S+)\s+filter\s') { $current = $Matches[1]; if (-not $map[$current]) { $map[$current] = [System.Collections.Generic.SortedSet[string]]::new() } }
        elseif ($current -and $l -match '^\s+Action:\s+"([^"]+)"') { [void]$map[$current].Add($Matches[1]) }
    }
    $map
}

function Test-Resolves([string[]]$IntentArgs) {
    $out = Invoke-Adb (@('shell', 'cmd', 'package', 'resolve-activity', '--brief') + $IntentArgs)
    $last = "$($out | Select-Object -Last 1)".Trim()
    if ($last -match $componentPattern) { $last } else { $null }
}

switch ($Mode) {
    'list' {
        foreach ($p in $Package) {
            $map = Get-SettingsActivities $p
            $rows = foreach ($k in ($map.Keys | Sort-Object)) {
                $actions = @($map[$k]) -join ', '
                if ($k -match $Filter -or $actions -match $Filter) { [pscustomobject]@{ Component = $k; Actions = $actions } }
            }
            Write-Host "== $p : $(@($rows).Count) of $($map.Count) activities match '$Filter' =="
            $rows | Format-Table -AutoSize -Wrap | Out-String -Width 220 | Write-Host
        }
        $fp = "$(Invoke-Adb 'shell', 'getprop', 'ro.build.fingerprint' | Select-Object -First 1)".Trim()
        Write-Host "Build: $fp"
    }
    'verify' {
        $file = Get-Content -Raw $Catalogue | ConvertFrom-Json
        foreach ($c in $file.controls) {
            foreach ($m in @($c.mechanism, $c.fallback)) {
                if (-not $m -or $m.type -ne 'intent') { continue }
                if ($m.component) {
                    if ($m.component -notmatch $componentPattern) { Write-Host "BAD   $($c.id): component '$($m.component)'"; continue }
                    # Single-quoted for the device shell so `$Inner` class names aren't expanded; the regex excludes quotes.
                    $r = Test-Resolves @('-n', "'$($m.component)'"); $what = $m.component
                }
                elseif ($m.action) {
                    if ($m.action -notmatch $actionPattern) { Write-Host "BAD   $($c.id): action '$($m.action)'"; continue }
                    # startActivity adds CATEGORY_DEFAULT implicitly, so resolve the same way.
                    $r = Test-Resolves @('-a', $m.action, '-c', 'android.intent.category.DEFAULT'); $what = $m.action
                }
                else { continue }
                $status = if ($r) { 'OK   ' } else { 'MISS ' }
                Write-Host ("{0} {1}: {2}{3}" -f $status, $c.id, $what, $(if ($r -and $r -ne $what) { " -> $r" } else { '' }))
            }
        }
        $fp = "$(Invoke-Adb 'shell', 'getprop', 'ro.build.fingerprint' | Select-Object -First 1)".Trim()
        Write-Host "Build: $fp"
    }
}
