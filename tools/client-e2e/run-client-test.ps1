# Runs test 2.1 (Execute) in the real client. Windows PowerShell 5.1 or later, on the desktop of the lab machine.
# Keys go to the client window as messages; the client does not need the focus. See README.md.
param(
    [int] $Runs = 1,
    [string] $Client = (Join-Path $PSScriptRoot '..\..\..\WoW-2.4.3-client'),
    [string] $Out = (Join-Path $PSScriptRoot '..\..\logs\client-e2e'),
    [string] $Account = 'tester',
    [string] $Secret = '1234', # local test account, see docs/test-account.md
    [int] $LoginScreenSeconds = 20,
    [int] $FightSeconds = 300,
    [string] $NeedsCommit = '6409fd70', # practice dummies that stay whole
    [string] $Mcp = 'http://127.0.0.1:18765/mcp'
)
$ErrorActionPreference = 'Stop'
$CHARACTER = 'Execute'; $SLOT = 1 # first character of the account
$Client = (Resolve-Path -LiteralPath $Client).Path
$exe = Join-Path $Client 'wowme.exe'
$config = Join-Path $Client 'WTF\Config.wtf'
$addon = Join-Path $Client 'Interface\AddOns\ClientE2E'
$record = Join-Path $Client "WTF\Account\$($Account.ToUpper())\SavedVariables\ClientE2E.lua"
$shots = Join-Path $Client 'Screenshots'
$errorsDir = Join-Path $Client 'Errors'

Add-Type -Namespace E2E -Name Win -MemberDefinition @'
[DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
[DllImport("user32.dll")] public static extern uint MapVirtualKey(uint code, uint type);
[DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
[DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
'@

# The build line of the last world start. A run is worthless on a server without $NeedsCommit.
function RunningBuild {
    $server = $PSScriptRoot
    while ($server -and !(Test-Path -LiteralPath (Join-Path $server 'logs\world.log'))) { $server = Split-Path $server }
    if (!$server) { throw 'logs\world.log not found above this folder.' }
    $line = Select-String -LiteralPath (Join-Path $server 'logs\world.log') -Pattern 'Build: ([0-9a-f]{7,40})\b.*$' | Select-Object -Last 1
    if (!$line) { throw 'No "Build:" line in logs\world.log.' }
    $commit = $line.Matches[0].Groups[1].Value
    & git -C $server merge-base --is-ancestor $NeedsCommit $commit
    [pscustomobject]@{ Text = $line.Line; Commit = $commit; Ok = $LASTEXITCODE -eq 0 }
}

function Tool([string] $name, [string] $arguments = '{}') {
    $body = '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"' + $name + '","arguments":' + $arguments + '}}'
    (Invoke-RestMethod -Uri $Mcp -Method Post -Body $body -ContentType 'application/json' -TimeoutSec 10).result.content[0].text
}
function Online { (Tool 'list_online') -match "`"name`":`"$CHARACTER`"" }
function Key([IntPtr] $window, [int] $vk) {
    $script:keys++
    if ([E2E.Win]::GetForegroundWindow() -eq $window) { $script:focused++ }
    $scan = [int64] ([E2E.Win]::MapVirtualKey($vk, 0)) -shl 16
    [void] [E2E.Win]::PostMessage($window, 0x100, [IntPtr] $vk, [IntPtr] ($scan -bor 1))
    Start-Sleep -Milliseconds 60
    [void] [E2E.Win]::PostMessage($window, 0x101, [IntPtr] $vk, [IntPtr] ($scan -bor 0xC0000001L))
    Start-Sleep -Milliseconds 60
}
function Text([IntPtr] $window, [string] $value) {
    foreach ($c in $value.ToCharArray()) {
        [void] [E2E.Win]::PostMessage($window, 0x102, [IntPtr] [int] $c, [IntPtr] 1)
        Start-Sleep -Milliseconds 40
    }
}
function NewFiles([string] $folder, [datetime] $since) {
    @(Get-ChildItem -LiteralPath $folder -File -ErrorAction SilentlyContinue | Where-Object LastWriteTime -gt $since)
}
function WaitUntil([int] $seconds, [scriptblock] $condition) {
    $end = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $end) { if (& $condition) { return $true }; Start-Sleep -Milliseconds 500 }
    return $false
}

$build = RunningBuild
if (!$build.Ok) { throw "The running world does not have commit $NeedsCommit. Rebuild and restart it first. Running: $($build.Text)" }
if (Get-Process wowme, Wow -ErrorAction SilentlyContinue) { throw 'A client is already running. Close it first; this script never touches it.' }
if ((Tool 'world_status') -notmatch '"online":0\b') { throw 'Somebody is online. Try again when the world is empty.' }
if (Test-Path -LiteralPath $addon) { throw "$addon already exists. Remove it first." }

function OneRun([string] $id, [string] $dir) {
    $script:keys = 0; $script:focused = 0
    $began = Get-Date
    $before = [E2E.Win]::GetForegroundWindow()
    $process = $null; $problem = ''; $note = ''; $setup = ''; $packets = ''
    $savedConfig = [IO.File]::ReadAllBytes($config)
    try {
        Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'ClientE2E') -Destination $addon -Recurse
        $plan = "ClientE2EPlan = { run = `"$id`", character = `"$CHARACTER`", target = `"Theramore Combat Dummy`", button = 4,`n" +
            "    spell = `"Execute`", hits = 2, seconds = $FightSeconds,`n" +
            "    full = 90, chooseSeconds = 45, swingSeconds = 15, startKey = `"F9`" }`n"
        [IO.File]::WriteAllText((Join-Path $addon 'Plan.lua'), $plan)
        $text = [Text.Encoding]::UTF8.GetString($savedConfig) -replace '(?m)^SET lastCharacterIndex .*?(\r?)$', "SET lastCharacterIndex `"$SLOT`"`$1"
        [IO.File]::WriteAllText($config, $text)

        $process = Start-Process -FilePath $exe -WorkingDirectory $Client -PassThru
        if (!(WaitUntil 60 { $process.Refresh(); $process.MainWindowHandle -ne [IntPtr]::Zero })) { throw 'No client window.' }
        $window = $process.MainWindowHandle
        Start-Sleep -Seconds 2
        [void] [E2E.Win]::SetForegroundWindow($before)
        Start-Sleep -Seconds $LoginScreenSeconds
        $process.Refresh(); $window = $process.MainWindowHandle
        Text $window $Account; Key $window 0x09; Text $window $Secret; Key $window 0x0D
        Start-Sleep -Seconds 10
        Key $window 0x0D
        if (!(WaitUntil 40 { Online })) { throw 'Login or character selection did not reach the world.' }
        Start-Sleep -Seconds 12 # loading screen
        $at = Tool 'inspect_player' "{`"name`":`"$CHARACTER`"}" | ConvertFrom-Json
        if ($at.map -ne 1 -or [math]::Abs($at.x + 3689.5) -gt 5 -or [math]::Abs($at.y + 4506) -gt 5) {
            $setup = "wrong place: map $($at.map), $($at.x), $($at.y). Run place-execute.ps1."
            throw 'setup'
        }
        # Setup only: step forward with W until the dummy in front is in melee range.
        for ($step = 0; $step -lt 12 -and $at.x -lt -3688.0; $step++) {
            $scan = [int64] ([E2E.Win]::MapVirtualKey(0x57, 0)) -shl 16
            [void] [E2E.Win]::PostMessage($window, 0x100, [IntPtr] 0x57, [IntPtr] ($scan -bor 1))
            Start-Sleep -Milliseconds 80
            [void] [E2E.Win]::PostMessage($window, 0x101, [IntPtr] 0x57, [IntPtr] ($scan -bor 0xC0000001L))
            Start-Sleep -Milliseconds 700
            $at = Tool 'inspect_player' "{`"name`":`"$CHARACTER`"}" | ConvertFrom-Json
        }
        "position $($at.x), $($at.y) after $step steps" | Write-Host
        # The observer ends every fight and every setup problem with its second picture, or with the record after a logout.
        $ended = { $process.HasExited -or @(NewFiles $shots $began).Count -ge 2 -or
            ((Test-Path -LiteralPath $record) -and (Get-Item -LiteralPath $record).LastWriteTime -gt $began) }
        # F9 goes to the next enemy until the observer accepts a whole dummy in melee range, then starts the swing.
        $end = (Get-Date).AddSeconds(75); $swung = $false
        while (!$swung -and (Get-Date) -lt $end -and !(& $ended)) {
            Key $window 0x78
            Start-Sleep -Milliseconds 700
            $swung = (Tool 'recent_packets' "{`"name`":`"$CHARACTER`",`"limit`":40}") -match 'SMSG_ATTACKERSTATEUPDATE'
        }
        if (!$swung) { $setup = 'no dummy could be attacked' }
        $end = (Get-Date).AddSeconds($FightSeconds + 15); $presses = 0
        while ($swung -and (Get-Date) -lt $end -and !(& $ended)) {
            Key $window 0x34 # 4: Execute on the normal action bar
            # A dummy is whole again after 10 seconds without damage, so the swing must not stop.
            if (++$presses % 3 -eq 0) { Key $window 0x78 }
            Start-Sleep -Milliseconds 1800
            $recent = Tool 'recent_packets' "{`"name`":`"$CHARACTER`",`"limit`":200}"
            if ($recent -match 'CMSG_CAST_SPELL' -or !$packets) { $packets = $recent }
        }
        if ($process.HasExited) { throw 'The client stopped during the fight.' }
        # The swing goes on until the dummy resets: that ends the combat, so that logging out is allowed.
        $patience = if ($swung) { 75 } else { 40 }
        if (!(WaitUntil $patience { (Test-Path -LiteralPath $record) -and (Get-Content -LiteralPath $record -Raw) -match $id })) {
            $note = 'No logout after the fight; the client was closed to save the record.' # reported, but the record is complete
        }
    } catch {
        if ($_.Exception.Message -ne 'setup') { $problem = $_.Exception.Message }
    } finally {
        # Only the client started above.
        if ($process -and !$process.HasExited) {
            [void] $process.CloseMainWindow()
            if (!$process.WaitForExit(30000)) { $process.Kill(); $problem = "$problem Client had to be killed.".Trim() }
        }
        [IO.File]::WriteAllBytes($config, $savedConfig)
        if (Test-Path -LiteralPath $addon) { Remove-Item -LiteralPath $addon -Recurse -Force }
    }
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    [IO.File]::WriteAllText((Join-Path $dir 'packets.json'), $packets)
    foreach ($f in @(NewFiles $shots $began) + @(NewFiles $errorsDir $began)) { Copy-Item -LiteralPath $f.FullName -Destination $dir }
    $crashed = @(NewFiles $errorsDir $began).Count -gt 0
    $kept = Join-Path $dir 'record.lua'
    $verdict = if ($setup) { 'INCONCLUSIVE' } else { 'NO RECORD' }; $checks = @()
    if ((Test-Path -LiteralPath $record) -and (Get-Item -LiteralPath $record).LastWriteTime -gt $began) {
        Copy-Item -LiteralPath $record -Destination $kept
        $result = & (Join-Path $PSScriptRoot 'evaluate.ps1') -Record $kept -RunId $id -Packets $packets
        # The observer knows the reason better than the runner.
        if ($setup -and !$result.Setup) {
            $result = & (Join-Path $PSScriptRoot 'evaluate.ps1') -Record $kept -RunId $id -Packets $packets -Setup $setup
        }
        $verdict = $result.Verdict; $checks = $result.Checks
        if ($setup -notlike 'wrong place*') { $setup = $result.Setup }
    }
    if ($crashed) { $verdict = 'FAIL' }
    [pscustomobject]@{ Run = $id; Verdict = $verdict; Setup = $setup; Build = $build.Text; Problem = $problem; Note = $note; Crashed = $crashed; Keys = $script:keys
        KeysWithFocus = $script:focused; Seconds = [int] ((Get-Date) - $began).TotalSeconds; Checks = $checks }
}

$batch = Get-Date -Format 'yyyyMMdd-HHmmss'
for ($i = 1; $i -le $Runs; $i++) {
    if (!(WaitUntil 90 { (Tool 'world_status') -match '"online":0\b' })) { throw 'The world is not empty between runs.' }
    $id = "$batch-$i"
    $dir = Join-Path $Out $id
    $r = OneRun $id $dir
    $r | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $dir 'result.json') -Encoding UTF8
    "Run $id : $($r.Verdict)  keys $($r.Keys), with focus $($r.KeysWithFocus), $($r.Seconds) s  $($r.Setup) $($r.Problem) $($r.Note)"
    $r.Checks | Format-Table -AutoSize | Out-String
    if ($r.Problem -or $r.Setup -or $r.Verdict -eq 'NO RECORD') { break }
}
