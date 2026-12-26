# 6.1b A character of a low level misses now and then, and a dummy dodges now and then: each about 1 in 28 blows.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester3'; Character = 'Overpower'; NeedsCommit = '35d96bd4'
    Seconds = 215
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no dummy in reach' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Overpower'; seconds = 15; setup = 'no blow on the dummy' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'many'; cond = 'wait'; wait = 155; seconds = 158 } }
    )
    NotProven = 'The exact chance: some hundred blows only show the order of size'
    Problem = { $all = @(Lines 'log' 'SWING_', 'by=Overpower').Count; if ($all -lt 60) { "only $all blows" } }
    Judge = {
        $all = @(Lines 'log' 'SWING_', 'by=Overpower').Count
        foreach ($how in 'MISS', 'DODGE') {
            $n = @(Lines 'log' 'SWING_MISSED', 'by=Overpower' | Where-Object { $_.F.how -eq $how }).Count
            # None in a hundred blows happens by chance about once in thirty times.
            Check "$($how): now and then" $(if ($n) { $n -le 0.12 * $all }) "$n of $all"
        }
    }
}
