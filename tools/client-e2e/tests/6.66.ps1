# 6.66 Arcane Missiles: a channel of 5 seconds with five missiles, which stops when the mage walks.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Stormcaller'; NeedsCommit = 'aec49411'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; cast = $true; own = $true; bars = $true; position = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # A second press would begin again.
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'channel'; cond = 'channeling'; seconds = 20; setup = 'Arcane Missiles did not start' } }
        @{ Keys = @(); Observe = @{ name = 'over'; cond = 'still'; seconds = 9 } }
        @{ Keys = @(); Observe = @{ name = 'counted'; cond = 'wait'; wait = 1.6; seconds = 4 } }
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'again'; cond = 'channeling'; seconds = 20; setup = 'Arcane Missiles did not start again' } }
        @{ Keys = @(); Observe = @{ name = 'halfway'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('W:300'); Every = 60000; Observe = @{ name = 'step'; cond = 'still'; seconds = 6 } }
        @{ Keys = @(); Observe = @{ name = 'nothing more'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The missiles in the air', 'Drain Life and other channels'
    Judge = {
        $hits = @(Lines 'log' 'spell=Arcane Missiles;by=Stormcaller' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $starts = @(Lines 'bars' 'spell=Arcane Missiles;channel=1')
        $one = First $starts
        if (!$one) { return }
        $end = First @(Lines 'bars' 'spell=none' | Where-Object At -gt $one.At)
        $long = $one.F.ends / 100 - $one.At
        Check 'The bar runs for 5 seconds' ($long -ge 4.6 -and $long -le 5.3) ('{0:0.0} s' -f $long)
        $again = First (Lines 'step' 'again')
        $n = @($hits | Where-Object { !$again -or $_.At -lt $again.At }).Count
        Check 'Five missiles reach the dummy' $(if ($again) { $n -eq 5 }) "$n"
        Check 'It lasts as long as the bar says' $(if ($end) { [math]::Abs($end.At - $one.F.ends / 100) -le 0.6 }) $(if ($end) { '{0:0.0} s' -f ($end.At - $one.At) })
        $own = @(Lines 'own'); $drop = $false
        for ($i = 1; $i -lt $own.Count; $i++) { if ($own[$i].F.health -lt $own[$i - 1].F.health) { $drop = $true } }
        Check 'The mage loses no health' (!$drop -and !@(Lines 'log' 'by=Stormcaller', 'to=Stormcaller').Count) $(if ($drop) { 'health lost' } else { 'none' })
        $moved = First (Lines 'step' 'step')
        if (!$moved) { return }
        $stop = First @(Lines 'bars' 'spell=none' | Where-Object At -ge $moved.At)
        # The runner needs up to a second for the key, so the time counts from the first yard. Without that, a late stop says nothing.
        $places = @(Lines 'position'); $walked = First @($places | Where-Object At -gt $moved.At)
        $from = if ($walked) { $walked.At } else { $moved.At }
        $slow = $stop -and $stop.At - $from -gt 1.5
        Check 'A step stops the bar' $(if ($stop) { if (!$slow) { $true } elseif ($walked) { $false } } elseif ($timeouts -contains 'step' -and ($walked -or !$places.Count)) { $false }) $(if ($stop) { '{0:0.0} s after {1}' -f ($stop.At - $from), $(if ($walked) { 'the first yard' } else { 'the step began' }) } elseif ($places.Count -and !$walked) { 'the mage did not walk' } else { 'it runs on' })
        # A missile that was already in the air may still land.
        $late = @($hits | Where-Object { $stop -and $_.At -gt $stop.At + 0.8 }).Count
        Check 'And no missile comes after it' $(if ($stop -and $finished.At - $stop.At -ge 2.5) { $late -eq 0 }) "$late"
    }
}
