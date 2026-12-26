# 6.133 Greaves of Regeneration give 18 health in 5 seconds, also in a fight. Bloodrage costs the health; the dummy does no harm.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester15'; Character = 'Regrown'; NeedsCommit = '35d96bd4'
    Seconds = 110
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; cast = $true; own = $true; combat = $true; tips = @(7); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        # Attack has no range for the client, so the next dummy is tried until a blow lands.
        @{ Keys = @('F9', 'F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Regrown'; seconds = 30; setup = 'no blow on the dummy' } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'wounded'; cond = 'missing'; health = 300; seconds = 10; setup = 'Bloodrage cost no health' } }
        @{ Keys = @('F7'); Every = 4000; Observe = @{ name = 'rest'; cond = 'wait'; wait = 32; seconds = 34 } }
    )
    NotProven = 'The recovery outside a fight'
    Problem = {
        $rest = Step 'rest'
        if ((Last (Lines 'tip7')).F.text -notmatch 'Regeneration') { 'the greaves are not worn' }
        elseif ($rest -and @(Lines 'combat' 'on=0' | Where-Object { $_.At -gt $rest.From -and $_.At -lt $rest.To }).Count) { 'the fight was over' }
        elseif ($rest -and @(Lines 'log' '_DAMAGE', 'to=Regrown' | Where-Object { $_.At -gt $rest.From }).Count) { 'somebody struck the warrior' }
    }
    Judge = {
        $rest = Step 'rest'
        $rises = @(Lines 'own' | Where-Object { $rest -and $_.At -ge $rest.From + 1 -and $_.At -le $rest.To })
        # From one rise to the last, so that a part of an interval does not count.
        $rate = if ($rises.Count -ge 3) { 5 * ($rises[-1].F.health - $rises[0].F.health) / ($rises[-1].At - $rises[0].At) }
        Check '18 health in 5 seconds' $(if ($null -ne $rate) { $rate -ge 15.5 -and $rate -le 20.5 } elseif ($rest) { $false }) $(if ($null -ne $rate) { '{0:0.0} in 5 seconds, {1} times' -f $rate, $rises.Count } else { "$($rises.Count) times more health" })
    }
}
