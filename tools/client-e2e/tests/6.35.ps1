# 6.35 A companion that heals gets half of the health as threat. Shadow Word: Death at a dummy costs the priest the health.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester6'; Character = 'Backlash'; NeedsCommit = '35d96bd4'
    Seconds = 170
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion Mender'; F3 = '/say .companion role 0 healer'; F4 = '/say .threat'; F9 = '/targetenemy' }
    Watch = @{ log = $true; cast = $true; chat = $true; own = $true; combat = $true; ally = 'Mender'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F3'); Every = 3000; Observe = @{ name = 'role'; cond = 'chat'; text = 'role set'; seconds = 10; setup = 'no role for the companion' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1', '3'); Every = 1700; Observe = @{ name = 'healed'; cond = 'log'; kind = 'SPELL_HEAL'; by = 'by=Mender'; to = 'to=Backlash'; seconds = 70 } }
        @{ Keys = @(); Observe = @{ name = 'settle'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'list'; cond = 'chat'; text = 'Threat on'; seconds = 8; setup = 'no answer to .threat' } }
        @{ Keys = @(); Observe = @{ name = 'read'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'A heal during a fight with an enemy that strikes', 'A heal at full health (6.33)'
    Problem = {
        $list = Step 'list'
        if ($list -and @(Lines 'ally' '_DAMAGE', 'by=Mender' | Where-Object { $_.At -le $list.To -and !$_.F.amount }).Count) { 'the companion did damage that is not known' }
    }
    Judge = {
        $healed = Step 'healed'
        Check 'The companion heals' $(if ($healed) { $healed.Met }) "$(@(Lines 'log' 'SPELL_HEAL', 'by=Mender').Count) heals"
        $list = Step 'list'
        if (!$healed.Met -or !$list) { return }
        $rows = @((Lines 'chat' | Where-Object { $_.At -ge $list.From } | ForEach-Object Text) -join "`n" -split '\\n|\n')
        $row = First @($rows -match '^\s*\d+\. Mender \d+')
        Check 'It is on the list' ([bool] $row) $(if ($row) { $row } else { $rows -join ' | ' })
        $on = First (Lines 'combat' 'on=1')
        $gained = 0; $last = $null
        foreach ($line in Lines 'own') {
            if ($last -and $on -and $line.At -ge $on.At -and $line.At -le $list.To -and $line.F.health -gt $last.F.health) { $gained += $line.F.health - $last.F.health }
            $last = $line
        }
        # It also strikes the dummy with its staff: every point of damage is a point of threat.
        $struck = [int] (Lines 'ally' '_DAMAGE', 'by=Mender' | Where-Object { $_.At -le $list.To } | ForEach-Object { [int] $_.F.amount } | Measure-Object -Sum).Sum
        $threat = if ($row -match 'Mender (\d+)') { [int] $Matches[1] }
        Check 'with half of the health it gave' $(if ($null -ne $threat -and $gained) { [math]::Abs($threat - $struck - $gained / 2) -le [math]::Max(3, 0.03 * $gained) }) "$threat threat for $gained health and $struck damage"
    }
}
