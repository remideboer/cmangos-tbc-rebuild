# 6.96 A bow of 2.9 seconds with a quiver of 15% shoots every 2.52 seconds.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Longshot'; NeedsCommit = '676370af'
    Seconds = 90
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ sheet = $true; log = $true; ammo = $true; repeats = 1 }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1'); Every = 60000; Observe = @{ name = 'first'; cond = 'log'; kind = 'RANGE_'; by = 'by=Longshot'; seconds = 12; setup = 'no Auto Shot' } }
        @{ Keys = @(); Observe = @{ name = 'shoot'; cond = 'wait'; wait = 26; seconds = 30 } }
    )
    NotProven = 'Haste from a spell'
    Judge = {
        $sheet = Last (Lines 'sheet')
        Check 'The character window says 2.52' $(if ($sheet) { [math]::Abs($sheet.F.ranged - 252) -le 1 }) "$($sheet.F.ranged / 100.0)"
        $shots = @(Lines 'log' 'RANGE_', 'by=Longshot')
        $every = if ($shots.Count -ge 5) { ($shots[-1].At - $shots[0].At) / ($shots.Count - 1) }
        # The server looks ten times a second whether the bow is ready.
        Check 'A shot every 2.5 seconds' $(if ($every) { $every -ge 2.45 -and $every -le 2.75 }) ('{0:0.00} s, {1} shots' -f $every, $shots.Count)
    }
}
