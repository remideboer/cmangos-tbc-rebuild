# 6.95 Spell haste makes the bar of Fireball shorter: 3.2 seconds instead of 3.5.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Spellhaste'; NeedsCommit = '676370af'
    Seconds = 80
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ sheet = $true; log = $true; cast = $true; bars = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1'); Every = 5000; Observe = @{ name = 'first'; cond = 'cast'; spell = 'Fireball'; seconds = 20; setup = 'no Fireball' } }
        @{ Keys = @('1'); Every = 5000; Observe = @{ name = 'second'; cond = 'cast'; spell = 'Fireball'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = 'The time in the tooltip of the spell', 'How often a spell is critical (6.94)'
    Judge = {
        $starts = @(Lines 'cast' 'start;spell=Fireball'); $ends = @(Lines 'cast' 'succeeded;spell=Fireball')
        $times = @(foreach ($end in $ends) { $start = Last @($starts | Where-Object At -lt $end.At); if ($start) { $end.At - $start.At } })
        $told = ($times | ForEach-Object { '{0:0.00} s' -f $_ }) -join ', '
        Check 'Fireball takes 3.2 seconds' $(if ($times.Count) { !@($times | Where-Object { [math]::Abs($_ - 3.2) -gt 0.2 }).Count }) $told
        $bar = @(BarRuns | Where-Object Spell -eq 'Fireball' | ForEach-Object { $_.Start - $_.From })
        Check 'The bar says so from the start' $(if ($bar.Count) { !@($bar | Where-Object { [math]::Abs($_ - 3.2) -gt 0.25 }).Count }) (($bar | ForEach-Object { '{0:0.00} s' -f $_ }) -join ', ')
    }
}
