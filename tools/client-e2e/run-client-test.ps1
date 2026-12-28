# Runs one test of tests\ in the real client. Windows PowerShell 5.1 or later, on the desktop of the lab machine.
# Keys go to the client window as messages; the client does not need the focus. See README.md.
param(
    [string] $Test = '2.1',
    [int] $Runs = 1,
    [int] $PlaceOnScreen = -1, # when the selection screen has another order than content/testers
    [switch] $DryRun, # shows login, character, keys and plan; starts nothing
    [string] $Client = (Join-Path $PSScriptRoot '..\..\..\WoW-2.4.3-client'),
    [string] $Out = (Join-Path $PSScriptRoot '..\..\logs\client-e2e'),
    [string] $Secret = '1234', # local test accounts, see docs/test-account.md
    [int] $LoginScreenSeconds = 20,
    [string] $NeedsCommit = '', # default: the commit in the test definition
    [string] $Mcp = 'http://127.0.0.1:18765/mcp',
    [string] $Meet = '', # only from run-two-clients.ps1: the folder in which two runners meet
    [string] $Role = '' # and which of the two this is: a or b
)
$ErrorActionPreference = 'Stop'
$definition = & (Join-Path $PSScriptRoot "tests\$Test.ps1")
$CHARACTER = $definition.Character; $Account = $definition.Account; $Steps = @($definition.Steps)
if (!$NeedsCommit) { $NeedsCommit = $definition.NeedsCommit }

# First folder at or above this one that has the path.
function Above([string] $path) {
    $folder = $PSScriptRoot
    while ($folder -and !(Test-Path -LiteralPath (Join-Path $folder $path))) { $folder = Split-Path $folder }
    if (!$folder) { throw "$path not found above this folder." }
    Join-Path $folder $path
}
# The server makes the characters file by file, so that is their place on the selection screen.
function Slot([string] $account, [string] $character) {
    $names = foreach ($file in Get-ChildItem -LiteralPath (Above 'content\testers') -Filter '*.yaml' | Sort-Object Name) {
        $yaml = Get-Content -LiteralPath $file.FullName -Raw
        $owner = if ($yaml -match '(?m)^account:\s*(\w+)') { $Matches[1] } else { 'tester' }
        if ($owner -eq $account) { [regex]::Matches($yaml, '(?m)^\s+- name:\s*(\w+)') | ForEach-Object { $_.Groups[1].Value } }
    }
    $slot = [array]::IndexOf(@($names), $character)
    if ($slot -lt 0) { throw "$character is not a character of login $account." }
    $slot
}
# '4' and 'F9' are keys; 'W:400' goes as far as 400 ms of running at 7 yards a second (pace.ps1); A and D turn, Q and E step aside; SPACE jumps and swims up, X swims down.
function KeyCode([string] $key) {
    switch -Regex ($key) {
        '^\d$' { return 0x30 + [int] $key }
        '^F(\d+)$' { return 0x6F + [int] $Matches[1] }
        '^([WASDQEX]):\d+$' { return [int] [char] $Matches[1] }
        '^SPACE:\d+$' { return 0x20 }
    }
    throw "Unknown key $key."
}
$SLOT = if ($PlaceOnScreen -ge 0) { $PlaceOnScreen } else { Slot $Account $CHARACTER }
$Steps | ForEach-Object { $_.Keys } | ForEach-Object { [void] (KeyCode $_) }

if ($DryRun) {
    "Test $Test : login $Account, character $CHARACTER at place $SLOT, needs commit $NeedsCommit"
    $Steps | ForEach-Object { '  {0,-15} keys {1} every {2} ms, at most {3} s' -f $_.Observe.name, "[$($_.Keys -join ' ')]", [int] $_.Every, $_.Observe.seconds }
    & (Join-Path $PSScriptRoot 'write-plan.ps1') -Test $Test -RunId 'dry-run'
    return
}

[void] (& (Join-Path $PSScriptRoot 'scenario.ps1') -Test $Test)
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
    $log = Above 'logs\world.log'
    $line = Select-String -LiteralPath $log -Pattern 'Build: ([0-9a-f]{7,40})\b.*$' | Select-Object -Last 1
    if (!$line) { throw 'No "Build:" line in logs\world.log.' }
    $commit = $line.Matches[0].Groups[1].Value
    & git -C (Split-Path $log) merge-base --is-ancestor $NeedsCommit $commit
    [pscustomobject]@{ Text = $line.Line; Commit = $commit; Ok = $LASTEXITCODE -eq 0 }
}

function Tool([string] $name, [string] $arguments = '{}') {
    $body = '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"' + $name + '","arguments":' + $arguments + '}}'
    (Invoke-RestMethod -Uri $Mcp -Method Post -Body $body -ContentType 'application/json' -TimeoutSec 10).result.content[0].text
}
function Online { (Tool 'list_online') -match "`"name`":`"$CHARACTER`"" }
function Key([IntPtr] $window, [int] $vk, [int] $hold = 60) {
    $script:keys++
    if ([E2E.Win]::GetForegroundWindow() -eq $window) { $script:focused++ }
    $scan = [int64] ([E2E.Win]::MapVirtualKey($vk, 0)) -shl 16
    [void] [E2E.Win]::PostMessage($window, 0x100, [IntPtr] $vk, [IntPtr] ($scan -bor 1))
    # During a long walk as well.
    $until = (Get-Date).AddMilliseconds($hold)
    if ($hold -ge 700) { while (($until - (Get-Date)).TotalMilliseconds -gt 250) { LookAtCompany; Start-Sleep -Milliseconds 100 } }
    $left = ($until - (Get-Date)).TotalMilliseconds
    if ($left -gt 0) { Start-Sleep -Milliseconds $left }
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
# Twice a second, for a test with Company, or as often as it can with Company = 'pace'; $script:doing is the step.
function LookAtCompany {
    if ((!$definition.Company -and !$definition.Chase) -or $script:doing -lt 0 -or ((Get-Date) - $script:counted).TotalSeconds -lt $(if ($definition.Company -eq 'pace') { 0.1 } else { 0.5 })) { return }
    $script:counted = Get-Date; $place = Place
    if ($definition.Chase) { $script:company += ChaseLine $script:doing $place }
    if (!$definition.Company) { return }
    $script:company += CompanyLine $script:doing $place
    if ($definition.Company -eq 'pace') { $script:company += PaceLine $script:doing $place }
}
function Place { Tool 'inspect_player' "{`"name`":`"$CHARACTER`"}" | ConvertFrom-Json }

$build = RunningBuild
if (!$build.Ok) { throw "The running world does not have commit $NeedsCommit. Rebuild and restart it first. Running: $($build.Text)" }
# Without it enemies stop at the first obstacle (the round of 24 December). The log says so from 32a2c66c on; the library must be there as well.
. (Join-Path $PSScriptRoot 'navigation.ps1')
. (Join-Path $PSScriptRoot 'tick-errors.ps1')
. (Join-Path $PSScriptRoot 'blows.ps1')
. (Join-Path $PSScriptRoot 'facing.ps1')
. (Join-Path $PSScriptRoot 'pace.ps1')
. (Join-Path $PSScriptRoot 'company.ps1')
. (Join-Path $PSScriptRoot 'route.ps1')
. (Join-Path $PSScriptRoot 'chase.ps1')
# The refresh at the start of the world says so; such a character can fall out of the world.
$last = @(Select-String -LiteralPath (Above 'logs\world.log') -Pattern 'Build: ', 'yards under the ground')
$low = @($last | Where-Object { $_.LineNumber -gt @($last | Where-Object Line -match 'Build: ')[-1].LineNumber -and $_.Line -match "\b${CHARACTER}: starts" })
if ($low.Count) { throw "Wrong start place: $($low[-1].Line)" }
function BrokenTicks { TickErrors @(Select-String -LiteralPath (Above 'logs\world.log') -Pattern 'World - tick' | ForEach-Object Line) }
# How many lines of world.log have the text that the test names in WorldLog.
function LinesInLog { @(Select-String -LiteralPath (Above 'logs\world.log') -SimpleMatch -Pattern $definition.WorldLog).Count }
function Saves { SaveFaults @(Select-String -LiteralPath (Above 'logs\world.log') -Pattern 'slow tick', 'save of characters' | ForEach-Object Line) }
$navigation = NavigationState @(Select-String -LiteralPath (Above 'logs\world.log') -Pattern 'Build: ', 'Navigation: ' | ForEach-Object Line)
if ($navigation -eq 'missing') { throw 'The running world says "Navigation: NOT loaded", so enemies do not walk around obstacles. Start it with start-world.ps1.' }
function Unread { @(UnreadBuildings @(Select-String -LiteralPath (Above 'logs\world.log') -Pattern 'Build: ', ' not loaded', 'read in part' | ForEach-Object Line)) }
if (@(Unread).Count) { throw "Enemies see and walk through what the world could not read: $((Unread) -join '; ')" }
if ($definition.Setting) {
    . (Join-Path $PSScriptRoot 'setting.ps1')
    $state = SettingState @(Select-String -LiteralPath (Above 'logs\world.log') -Pattern 'Build: ', 'Setting: ' | ForEach-Object Line) $definition.Setting
    if ($state -eq 'unknown') {
        $file = Get-Item -LiteralPath (Above 'conf\local-mangosd.conf')
        $listens = Get-NetTCPConnection -State Listen -LocalPort 8085 -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($listens) { $state = SettingInFile (Get-Content -LiteralPath $file.FullName) $file.LastWriteTime (Get-Process -Id $listens.OwningProcess).StartTime $definition.Setting }
    }
    if ($state -ne 'on') { throw "$Test needs $($definition.Setting) = 1 at the start of the world; world.log says: $state." }
}
$world = Get-NetTCPConnection -State Listen -LocalPort 8085 -ErrorAction SilentlyContinue | Select-Object -First 1
if (!$world -or !((Get-Process -Id $world.OwningProcess).Modules | Where-Object ModuleName -eq 'tbcnav.dll')) { throw 'The running world has no tbcnav.dll, so enemies do not walk around obstacles. Start it with start-world.ps1.' }
. (Join-Path $PSScriptRoot 'two-clients.ps1')
if ($Meet -and $Runs -ne 1) { throw 'Two clients do one run at a time.' }
if (@(Strangers @(Get-Process wowme, Wow -ErrorAction SilentlyContinue | ForEach-Object Id) $Meet $Role 'client').Count) { throw 'A client is already running. Close it first; this script never touches it.' }
# A character stays for a minute after its client was closed in a fight.
# Of two clients the other one may be there.
function WorldEmpty {
    if (!$Meet) { return (Tool 'world_status') -match '"online":0\b' }
    @(Strangers @([regex]::Matches((Tool 'list_online'), '"name":"(\w+)"') | ForEach-Object { $_.Groups[1].Value }) $Meet $Role 'who').Count -eq 0
}
if (!(WaitUntil 90 { WorldEmpty })) { throw 'Somebody is online. Try again when the world is empty.' }
if (Test-Path -LiteralPath $addon) { throw "$addon already exists. Remove it first." }

# Presses the keys of a step until the observer takes the picture (jpg) of that step. A tga picture ends the test.
function PressSteps([IntPtr] $window, $process, [datetime] $began) {
    $current = -1; $next = 0; $due = $null; $deadline = $null; $asked = Get-Date
    $back = 0; $heard = Get-Date; $facing = $null; $point = 0; $stuck = 0; $was = $null
    while ($true) {
        if ($process.HasExited) { throw 'The client stopped during the test.' }
        $files = NewFiles $shots $began
        if (@($files | Where-Object Extension -eq '.tga').Count) { return '' }
        if ((Test-Path -LiteralPath $record) -and (Get-Item -LiteralPath $record).LastWriteTime -gt $began) { return '' }
        $reached = @($files | Where-Object Extension -eq '.jpg').Count
        $now = Get-Date
        if ($reached -ne $current) {
            for ($i = [math]::Max(0, $current); $i -lt $reached -and $i -lt $Steps.Count; $i++) { Tell $Meet $Role $Steps[$i].Observe.name }
            $current = $reached; $next = 0; $due = $now; $point = 0; $stuck = 0; $was = $null
            # Steering waits for a picture that is already on its way: one tap too many turns away again.
            if ($current -lt $Steps.Count -and $Steps[$current].After) { $due = $now.AddMilliseconds($Steps[$current].After) }
            $limit = if ($current -lt $Steps.Count) { $Steps[$current].Observe.seconds } else { 0 }
            $deadline = $now.AddSeconds($limit + 10)
        }
        # Normally the observer is first, with a reason in the record.
        if ($now -gt $deadline) { return "no sign of the observer after step $current" }
        $script:doing = $current; LookAtCompany
        $turn = Turn $Meet $Role $(if ($current -lt $Steps.Count) { $Steps[$current] })
        if ($turn -eq 'gone') { return "the other client stopped before '$($Steps[$current].WaitFor)'" }
        $route = @(if ($turn -eq 'go' -and $current -lt $Steps.Count -and $Steps[$current].Route) { $Steps[$current].Route })
        if ($point -lt $route.Count) {
            $me = Place
            if ($null -eq $me.o) { throw 'The running world does not tell which way the player looks. Rebuild it first.' }
            $move = RouteMove $me $route $point; $point = $move.Index
            if ($move.Walk) {
                $stuck = if ($was -and [math]::Abs($was.x - $me.x) + [math]::Abs($was.y - $me.y) -lt 0.5) { $stuck + 1 } else { 0 }
                if ($stuck -ge 4) { return "the route of '$($Steps[$current].Observe.name)' is blocked at $($me.x), $($me.y)" }
                $was = $me
                if ($move.Turn) { Key $window (KeyCode $move.Turn) ([int] ($move.Turn -split ':')[1]) }
                Key $window 0x57 (HoldFor $move.Walk ([int] ($move.Walk -split ':')[1]) $me.runSpeed)
                Start-Sleep -Milliseconds 250 # the world hears where the character stopped
                continue
            }
            $due = Get-Date
        }
        $keys = @(if ($turn -eq 'go' -and $current -lt $Steps.Count) { $Steps[$current].Keys }) # @() outside: a list of one key must stay a list
        if ($keys.Count -and $now -ge $due) {
            $key = $keys[$next % $keys.Count]; $next++
            if ($key -match ':(\d+)$') { $held = [int] $Matches[1]; Key $window (KeyCode $key) (HoldFor $key $held $(if ($key -match '^[WQE]') { (Place).runSpeed })) } else { Key $window (KeyCode $key) }
            $due = (Get-Date).AddMilliseconds($Steps[$current].Every)
        }
        # Turn towards the enemy again when the server says that the player faces the wrong way.
        if ($current -lt $Steps.Count -and (MayTurn $definition $Steps[$current]) -and ($now - $heard).TotalSeconds -ge 1) {
            $heard = $now
            $seen = @((Tool 'recent_packets' "{`"name`":`"$CHARACTER`",`"limit`":64}" | ConvertFrom-Json).packets | ForEach-Object { "$($_.dir) $($_.name) $($_.len)" })
            $back = StepsBack $back @(if ($null -ne $facing) { NewPackets $facing $seen }); $facing = $seen
            if ($back) { $back--; $script:turned++; Key $window (KeyCode 'S:300') 300 }
        }
        # What the server says about the blows, for a test that counts them.
        if ($definition.Blows -and ((Get-Date) - $script:looked).TotalSeconds -ge 1.5) {
            $script:looked = Get-Date
            $rows = @((Tool 'recent_packets' "{`"name`":`"$CHARACTER`",`"limit`":64}" | ConvertFrom-Json).packets | ForEach-Object { "$($_.dir) $($_.name) $($_.len)" })
            $script:blows += @(NewPackets $script:rows $rows | Where-Object { $_ -match 'SMSG_ATTACKERSTATEUPDATE' } | ForEach-Object { ($_ -split ' ')[2] }); $script:rows = $rows
            if (((Get-Date) - $script:inspected).TotalSeconds -ge 20) {
                $script:inspected = Get-Date; $p = Place
                if ($null -ne $p.missOnVictim) { $script:aim += "hitBonus=$($p.hitBonus) missOnVictim=$([math]::Round($p.missOnVictim, 4))" }
            }
        }
        # A fight fills the list of the server within seconds. PacketsKeep joins the looks, so that a long order of packets can be seen.
        if ($definition.PacketsKeep -and ((Get-Date) - $asked).TotalSeconds -ge 0.5) {
            $asked = Get-Date
            $rows = @((Tool 'recent_packets' "{`"name`":`"$CHARACTER`",`"limit`":64}" | ConvertFrom-Json).packets | ForEach-Object { "$($_.dir) $($_.name) $($_.len)" })
            $script:packets += (@(JoinPackets $script:rows $rows) -join "`n") + "`n"; $script:rows = $rows
        }
        # Only the last 200 packets are kept by the server, so look now and then.
        $until = if ($definition.PacketsUntil) { $definition.PacketsUntil } else { 'CMSG_CAST_SPELL' }
        if (!$definition.PacketsKeep -and ((Get-Date) - $asked).TotalSeconds -ge 1.5 -and $script:packets -notmatch $until) {
            $script:packets = Tool 'recent_packets' "{`"name`":`"$CHARACTER`",`"limit`":200}"; $asked = Get-Date
        }
        Start-Sleep -Milliseconds 100
    }
}

function OneRun([string] $id, [string] $dir) {
    $script:keys = 0; $script:focused = 0; $script:turned = 0; $script:packets = ''
    $script:company = @(); $script:doing = -1; $script:counted = [datetime]::MinValue
    $script:rows = @(); $script:blows = @(); $script:aim = @(); $script:looked = $script:inspected = [datetime]::MinValue
    $began = Get-Date; $ticks = BrokenTicks
    $saves = if ($definition.Saves) { Saves }
    $told = if ($definition.WorldLog) { LinesInLog }
    $before = [E2E.Win]::GetForegroundWindow()
    $process = $null; $problem = ''; $note = [string] $definition.Moves; $setup = ''
    $savedConfig = [IO.File]::ReadAllBytes($config)
    try {
        Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'ClientE2E') -Destination $addon -Recurse
        [IO.File]::WriteAllText((Join-Path $addon 'Plan.lua'), (& (Join-Path $PSScriptRoot 'write-plan.ps1') -Test $Test -RunId $id))
        $text = [Text.Encoding]::UTF8.GetString($savedConfig) -replace '(?m)^SET lastCharacterIndex .*?(\r?)$', "SET lastCharacterIndex `"$SLOT`"`$1"
        # A remembered account name puts the cursor in the field of the password.
        $text = $text -replace '(?m)^SET accountName .*\r?\n', ''
        [IO.File]::WriteAllText($config, $text)

        $process = Start-Process -FilePath $exe -WorkingDirectory $Client -PassThru
        Tell $Meet $Role 'who' $CHARACTER; Tell $Meet $Role 'client' $process.Id
        if (!(WaitUntil 60 { $process.Refresh(); $process.MainWindowHandle -ne [IntPtr]::Zero })) { throw 'No client window.' }
        Start-Sleep -Seconds 2
        [void] [E2E.Win]::SetForegroundWindow($before)
        Start-Sleep -Seconds $LoginScreenSeconds
        $process.Refresh(); $window = $process.MainWindowHandle
        Text $window $Account; Key $window 0x09; Text $window $Secret; Key $window 0x0D
        Start-Sleep -Seconds 10
        Key $window 0x0D
        # Another character in the world means a wrong place on the selection screen; then this fails too.
        if (!(WaitUntil 40 { Online })) { throw "Login or character selection did not bring $CHARACTER into the world." }
        Start-Sleep -Seconds $(if ($definition.Loading) { $definition.Loading } else { 12 }) # loading screen
        Tell $Meet $Role 'world'
        $at = Place; $want = $definition.Place
        if ($want -and ($at.map -ne $want.map -or [math]::Abs($at.x - $want.x) -gt $want.radius -or [math]::Abs($at.y - $want.y) -gt $want.radius)) {
            $setup = "wrong place: map $($at.map), $($at.x), $($at.y). $($want.fix)"
            throw 'setup'
        }
        # Setup only: W towards a higher x, S away from it.
        $walk = $definition.Walk
        for ($i = 0; $walk -and $i -lt 12; $i++) {
            $far = if ($walk.key -eq 0x57) { $at.x -ge $walk.x } else { $at.x -le $walk.x }
            if ($far) { break }
            Key $window $walk.key $walk.hold
            Start-Sleep -Milliseconds 700
            $at = Place
        }
        "position $($at.x), $($at.y)" | Write-Host
        $problem = PressSteps $window $process $began
        if (!(WaitUntil $definition.Patience { (Test-Path -LiteralPath $record) -and (Get-Content -LiteralPath $record -Raw) -match [regex]::Escape($id) })) {
            $note = "$note No logout after the test; the client was closed to save the record.".Trim()
        }
    } catch {
        if ($_.Exception.Message -ne 'setup') { $problem = $_.Exception.Message }
    } finally {
        # Only the client started above.
        if ($process -and !$process.HasExited) {
            [void] $process.CloseMainWindow()
            if (!$process.WaitForExit(30000)) { $process.Kill(); [void] $process.WaitForExit(5000); $problem = "$problem Client had to be killed.".Trim() }
        }
        Tell $Meet $Role 'end' $problem
        [IO.File]::WriteAllBytes($config, $savedConfig)
        if (Test-Path -LiteralPath $addon) { Remove-Item -LiteralPath $addon -Recurse -Force }
    }
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    if ($saves) {
        Start-Sleep -Seconds 3 # the character is saved after the logout
        $now = Saves
        $script:packets += "`nserver saves slow=$($now.Slow - $saves.Slow) lost=$($now.Lost - $saves.Lost) measured=$($now.Measured)"
    }
    if ($definition.WorldLog) {
        Start-Sleep -Seconds 3 # written after the logout
        $script:packets += "`nserver log new=$((LinesInLog) - $told)"
    }
    if ($definition.Blows) { $script:packets += "`nserver blows=$($script:blows.Count) lengths=$(@($script:blows | Group-Object | ForEach-Object { "$($_.Name)x$($_.Count)" }) -join ',') $(@($script:aim | Select-Object -Unique) -join ', ')" }
    if ($script:company.Count) { $script:packets += "`n" + ($script:company -join "`n") }
    [IO.File]::WriteAllText((Join-Path $dir 'packets.json'), $script:packets)
    foreach ($f in @(NewFiles $shots $began) + @(NewFiles $errorsDir $began)) { Copy-Item -LiteralPath $f.FullName -Destination $dir }
    $crashed = @(NewFiles $errorsDir $began).Count -gt 0
    $kept = Join-Path $dir 'record.lua'
    $verdict = if ($setup) { 'INCONCLUSIVE' } else { 'NO RECORD' }; $checks = @(); $lua = @(); $result = $null
    if ((Test-Path -LiteralPath $record) -and (Get-Item -LiteralPath $record).LastWriteTime -gt $began) {
        Copy-Item -LiteralPath $record -Destination $kept
        # A wrong place comes from the runner; for all else the observer knows the reason.
        $result = & (Join-Path $PSScriptRoot 'evaluate.ps1') -Test $Test -Record $kept -RunId $id -Packets $script:packets -Setup $setup -TickErrors ([math]::Max(0, (BrokenTicks) - $ticks))
        $verdict = $result.Verdict; $checks = $result.Checks; $setup = $result.Setup; $lua = $result.LuaErrors
        if ($result.WrongWay) { $note = "$note The player faced the wrong way $($result.WrongWay) times; $($script:turned) steps back.".Trim() }
    }
    if ($result.NoSight) { $note = "$note Target not in line of sight: $($result.NoSight).".Trim() }
    if ($crashed) { $verdict = 'FAIL' }
    [pscustomobject]@{ Test = $Test; Run = $id; Verdict = $verdict; Setup = $setup; Build = $build.Text; Problem = $problem; Note = $note; Crashed = $crashed
        Keys = $script:keys; KeysWithFocus = $script:focused; Seconds = [int] ((Get-Date) - $began).TotalSeconds; Checks = $checks
        LuaErrors = @($lua); NotProven = @($definition.NotProven) }
}

$batch = Get-Date -Format 'yyyyMMdd-HHmmss'
$again = '' # a login that failed says nothing about the test (6.42, 24 December), so the client starts once more
for ($i = 1; $i -le $Runs; $i++) {
    if (!(WaitUntil 90 { WorldEmpty })) { throw 'The world is not empty between runs.' }
    $id = "$batch-$Test-$i$again"
    $dir = Join-Path $Out $id
    $r = OneRun $id $dir
    $r | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $dir 'result.json') -Encoding UTF8
    "Run $id : $($r.Verdict)  keys $($r.Keys), with focus $($r.KeysWithFocus), $($r.Seconds) s  $($r.Setup) $($r.Problem) $($r.Note)"
    $r.Checks | Format-Table -AutoSize | Out-String
    if ($r.LuaErrors) { "Lua errors: $($r.LuaErrors -join '; ')" }
    "Not proven: $($r.NotProven -join '; ')"
    if (@(Unread).Count) { Write-Warning "During this run the world could not read: $((Unread) -join '; ')" }
    if (!$again -and $r.Problem -like 'Login or character selection did not bring*' -and !$r.Crashed) { $again = 'b'; $i--; continue }
    if ($r.Problem -or $r.Setup -or $r.Verdict -eq 'NO RECORD') { break }
}
