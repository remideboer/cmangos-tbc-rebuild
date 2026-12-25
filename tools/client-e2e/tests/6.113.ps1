# 6.113 Two trinkets with a chance on each blow: Romulo's Poison, and Haste of the Dragonspine Trophy at most once in 20 seconds.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Trinketeer'; NeedsCommit = '676370af'
    Seconds = 320
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F7 = '/startattack'; F9 = '/targetenemy' }
    Watch = @{ sheet = $true; log = $true; auras = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy in front' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'first'; cond = 'log'; kind = 'SWING_'; by = 'by=Trinketeer'; seconds = 15; setup = 'no blow' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'fight'; cond = 'wait'; wait = 240; seconds = 245 } }
    )
    NotProven = 'The exact chance'
    Judge = {
        $fight = Step 'fight'
        $long = $fight -and $fight.To - $fight.From -ge 200
        $poison = @(Lines 'log' "spell=Romulo's Poison", 'by=Trinketeer')
        Check "Romulo's Poison strikes" $(if ($poison.Count) { $true } elseif ($long) { $false }) "$($poison.Count) times"
        $haste = @(Spans 'buffs' 'Haste')
        Check 'Haste comes' $(if ($haste.Count) { $true } elseif ($long) { $false }) "$($haste.Count) times"
        $whole = @($haste | Where-Object To)
        Check 'for 10 seconds' $(if ($whole.Count) { !@($whole | Where-Object { [math]::Abs($_.To - $_.From - 10) -gt 0.6 }).Count }) (($whole | ForEach-Object { '{0:0.0}' -f ($_.To - $_.From) }) -join ', ')
        $gaps = @(for ($i = 1; $i -lt $haste.Count; $i++) { $haste[$i].From - $haste[$i - 1].From })
        Check 'Never twice in 20 seconds' $(if ($gaps.Count) { ($gaps | Measure-Object -Minimum).Minimum -ge 19.7 }) (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')
        $on = First $haste
        $slow = if ($on) { (Held 'sheet' ($on.From - 0.6)).F }; $fast = if ($on) { (Held 'sheet' ($on.From + 1.5)).F }
        Check 'The rogue strikes faster with it' $(if ($slow -and $fast) { $fast.speed -lt $slow.speed }) "$($slow.speed / 100.0) to $($fast.speed / 100.0) s"
    }
}
