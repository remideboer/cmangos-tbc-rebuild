# 4.1 to 4.3: experience for one kill. The character strikes first, its companion kills. The amounts are a custom rule of this server.
param([Parameter(Mandatory)] [hashtable] $Who, [Parameter(Mandatory)] [int] $Xp, [string] $Enemy = 'none', [string] $Starts, [int] $Every = 3600, [switch] $Walk)
$select = @{ name = 'select'; cond = 'target'; unit = $Enemy; full = 100; range = 1; seconds = 40; clear = 'F9'; setup = 'no whole enemy within range' }
$watch = @{ xp = $true; log = $true; deaths = $true; chat = $true; enemy = $Enemy }
if ($Starts) { $select.starts = $Starts; $watch.starts = $Starts }
$Who + @{
    Account = 'tester2'; NeedsCommit = 'f9afd9f6'
    Seconds = 200
    Patience = 40
    Casts = $false
    Xp = $Xp
    Helpers = @{ F6 = '/say .companion Helper'; F9 = $(if ($Starts) { '/targetenemy' } else { "/target $Enemy" }); F7 = '/petattack' }
    Watch = $watch
    Steps = @(
        @{ Keys = @('F6'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        # The character starts with its face to them, but they wander.
        @{ Keys = $(if ($Walk) { 'F9', 'W:300' } else { , 'F9' }); Every = 700; Observe = $select }
        @{ Keys = @('1'); Every = $Every; Observe = @{ name = 'first blow'; cond = 'log'; kind = '_DAMAGE'; by = "by=$($Who.Character)"; seconds = 30; setup = 'the character did not hurt the enemy' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'kill'; cond = 'over'; seconds = 60; setup = 'the enemy did not die' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = 'The text in the chat window', 'Kills without a companion, and in a group'
    Problem = {
        $blow = First @(Lines 'log' "by=$($definition.Character)" | Where-Object Text -match '^\w+_DAMAGE')
        $early = First @(Lines 'enemy' | Where-Object { $blow -and $_.At -lt $blow.At - 0.3 -and $_.F.health -lt 100 })
        $dead = @(Lines 'death' | Where-Object { $blow -and $_.At -ge $blow.At - 0.3 })
        if (!$blow) { 'the character did not hurt the enemy' }
        elseif ($early) { 'somebody else struck first' }
        elseif (!$dead.Count) { 'nothing died' }
        elseif ($dead[0].Text -ne $blow.F.to) { "$($dead[0].Text) died first" }
        elseif ($dead.Count -gt 1 -and $dead[1].At - $dead[0].At -lt 1.5) { 'two enemies died at the same time' }
    }
    Judge = {
        $blow = First @(Lines 'log' "by=$($definition.Character)" | Where-Object Text -match '^\w+_DAMAGE')
        $dead = First @(Lines 'death' | Where-Object { $blow -and $_.At -ge $blow.At - 0.3 })
        if (!$dead) { return }
        $before = Last @(Lines 'xp' | Where-Object At -lt ($dead.At - 0.5))
        $after = First @(Lines 'xp' | Where-Object { $_.At -ge $dead.At - 0.5 -and $_.At -le $dead.At + 1.5 })
        $gained = if ($after) { $after.F.now - $before.F.now } else { 0 }
        $known = $before -and (!$after -or $after.F.level -eq $before.F.level) -and $finished -and $finished.At -ge $dead.At + 1.5
        Check "The kill gives $($definition.Xp) experience" $(if ($known) { $gained -eq $definition.Xp }) "$gained for $($dead.Text)"
    }
}
