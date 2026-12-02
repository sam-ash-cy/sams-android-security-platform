<#
.SYNOPSIS
  Finds the settings keys behind a UI toggle (ADR 0011). ADB only, read-only on the device.

.DESCRIPTION
  run       Snapshot, wait while you flip one toggle on the phone, snapshot again, diff.
  snapshot  Save one snapshot:  -Name before
  diff      Compare two saved snapshots:  -Before before -After after

  A snapshot holds `settings list global|secure|system`, a few `dumpsys` services and
  ro.build.fingerprint. Snapshots stay on this PC in -OutDir (git-ignored). They can hold
  device identifiers, so don't share them; the diff output masks values of known identifier keys.

.EXAMPLE
  ./tools/settings-diff/settings-diff.ps1 run -Label autoblocker
#>
param(
    [Parameter(Position = 0)][ValidateSet('run', 'snapshot', 'diff')][string]$Mode = 'run',
    [ValidatePattern('^[A-Za-z0-9_-]{1,40}$')][string]$Name = 'before',
    [ValidatePattern('^[A-Za-z0-9_-]{1,40}$')][string]$Before = 'before',
    [ValidatePattern('^[A-Za-z0-9_-]{1,40}$')][string]$After = 'after',
    [ValidatePattern('^[a-z0-9-]{1,40}$')][string]$Label = 'toggle',
    [ValidatePattern('^[A-Za-z0-9.:_-]{1,64}$')][string]$Serial,
    [string]$OutDir = (Join-Path $PSScriptRoot 'out'),
    [ValidatePattern('^[a-z_]{1,40}$')][string[]]$Dumpsys = @('lock_settings', 'device_policy')
)
$ErrorActionPreference = 'Stop'
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
if (-not (Test-Path $adb)) { $adb = 'adb' }
$namespaces = 'global', 'secure', 'system'
# Values of these keys identify the device or its owner; they're masked in printed output.
$sensitive = '(?i)(android_id|bluetooth_(address|name)|device_name|wifi_.*ssid|.*_token|.*account.*|.*imei.*|.*serial.*)'

function Invoke-Adb([string[]]$AdbArgs) {
    $all = @(); if ($Serial) { $all += '-s', $Serial }; $all += $AdbArgs
    $out = & $adb @all
    if ($LASTEXITCODE -ne 0) { throw "adb $($AdbArgs -join ' ') failed (is one device connected with USB debugging on?)" }
    $out
}

function ConvertFrom-SettingsList([string[]]$Lines) {
    $map = [ordered]@{}; $last = $null
    foreach ($l in $Lines) {
        $i = $l.IndexOf('=')
        if ($i -gt 0) { $last = $l.Substring(0, $i); $map[$last] = $l.Substring($i + 1) }
        elseif ($last) { $map[$last] += "`n$l" }   # value that spans lines
    }
    $map
}

function Save-Snapshot([string]$SnapName) {
    $dir = Join-Path $OutDir $SnapName
    New-Item -ItemType Directory -Force $dir | Out-Null
    foreach ($ns in $namespaces) {
        Invoke-Adb 'shell', 'settings', 'list', $ns | Set-Content -Encoding utf8 (Join-Path $dir "$ns.txt")
    }
    foreach ($svc in $Dumpsys) {
        try { Invoke-Adb 'shell', 'dumpsys', $svc | Set-Content -Encoding utf8 (Join-Path $dir "dumpsys-$svc.txt") }
        catch { Write-Warning "dumpsys $svc unavailable" }
    }
    "$(Invoke-Adb 'shell', 'getprop', 'ro.build.fingerprint' | Select-Object -First 1)".Trim() |
        Set-Content -Encoding utf8 (Join-Path $dir 'fingerprint.txt')
    Write-Host "Saved snapshot '$SnapName' to $dir"
}

function Format-Value([string]$Key, $Value) {
    if ($null -eq $Value) { return '<unset>' }
    if ($Key -match "^$sensitive$") { return '<masked>' }
    $Value
}

function Compare-Snapshots([string]$A, [string]$B) {
    $da = Join-Path $OutDir $A; $db = Join-Path $OutDir $B
    foreach ($d in $da, $db) { if (-not (Test-Path (Join-Path $d 'secure.txt'))) { throw "No snapshot at $d" } }
    $fingerprint = (Get-Content (Join-Path $db 'fingerprint.txt') -ErrorAction SilentlyContinue | Select-Object -First 1)
    $changes = @()
    foreach ($ns in $namespaces) {
        $x = ConvertFrom-SettingsList (Get-Content (Join-Path $da "$ns.txt"))
        $y = ConvertFrom-SettingsList (Get-Content (Join-Path $db "$ns.txt"))
        foreach ($k in (@($x.Keys) + @($y.Keys) | Sort-Object -Unique -CaseSensitive)) {
            if ($x[$k] -cne $y[$k]) { $changes += [pscustomobject]@{ Namespace = $ns; Key = $k; Before = $x[$k]; After = $y[$k] } }
        }
    }
    Write-Host "`n== Settings changes ($($changes.Count)) =="
    foreach ($c in $changes) {
        Write-Host ("{0}/{1}: {2} -> {3}" -f $c.Namespace, $c.Key, (Format-Value $c.Key $c.Before), (Format-Value $c.Key $c.After))
    }
    foreach ($f in Get-ChildItem $da -Filter 'dumpsys-*.txt') {
        $other = Join-Path $db $f.Name
        if (-not (Test-Path $other)) { continue }
        $d = Compare-Object (Get-Content $f.FullName) (Get-Content $other)
        if ($d) {
            Write-Host "`n== $($f.BaseName) ($(@($d).Count) changed lines, first 20) =="
            $d | Select-Object -First 20 | ForEach-Object { Write-Host ("{0} {1}" -f $(if ($_.SideIndicator -eq '=>') { '+' } else { '-' }), $_.InputObject) }
        }
    }
    # Candidate entries stay low-confidence until ADR 0011's promotion rule holds.
    $n = 0
    $candidates = foreach ($c in $changes) {
        if ($c.Key -notmatch '^[A-Za-z0-9_.:-]+$' -or $c.Key -match "^$sensitive$") { continue }
        $n++
        [ordered]@{
            id         = if ($n -eq 1) { "samsung.$Label" } else { "samsung.$Label-$n" }
            title      = 'TODO'
            summary    = 'TODO'
            category   = 'samsung-protections'
            oem        = @('samsung')
            mechanism  = [ordered]@{ type = 'setting'; namespace = $c.Namespace; key = $c.Key }
            hardened   = if ($null -eq $c.After) { 'TODO' } else { $c.After }
            tier       = 'write_secure_settings'
            risk       = 'medium'
            confidence = 'partial'
            fallback   = [ordered]@{ type = 'intent'; action = 'android.settings.SECURITY_SETTINGS' }
            sources    = @("settings-diff on $fingerprint")
        }
    }
    if ($candidates) {
        Write-Host "`n== Candidate catalogue entries (review before use) =="
        @($candidates) | ConvertTo-Json -Depth 5 | Write-Host
    }
    elseif (-not $changes) { Write-Host 'No settings changed. The toggle may live in a Samsung app database instead; check the dumpsys diff.' }
}

switch ($Mode) {
    'snapshot' { Save-Snapshot $Name }
    'diff' { Compare-Snapshots $Before $After }
    'run' {
        Save-Snapshot $Before
        Read-Host "Flip ONE toggle on the phone now, then press Enter"
        Save-Snapshot $After
        Compare-Snapshots $Before $After
    }
}
