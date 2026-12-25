# 6.150 Blackmoss the Fetid comes to a hunter who shoots once and stands still, without healing on the way.
$enemy = 'Blackmoss the Fetid'
@{
    Account = 'tester2'; Character = 'Rare'; NeedsCommit = '676370af'
    Seconds = 100
    Patience = 5 # he fights on: no logout, the client is closed
    Casts = $false
    Helpers = @{ F8 = '/stopattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; near = $true; combat = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 100; range = 1; seconds = 40; clear = 'F9'; setup = 'Blackmoss is not in range' } }
        @{ Keys = @('1'); Every = 60000; Observe = @{ name = 'shot'; cond = 'log'; kind = 'RANGE_DAMAGE'; by = 'by=Rare'; seconds = 12; setup = 'the arrow did not hit' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'comes'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; to = 'to=Rare'; seconds = 25 } }
    )
    NotProven = 'That he walks without a stop; see the pictures', 'The way around the root (6.149 for a companion)'
    Problem = { OtherAttacker 'Blackmoss the Fetid' }
    Judge = {
        $shot = First (Lines 'log' 'RANGE_DAMAGE', 'by=Rare'); $comes = Step 'comes'
        $blow = First (Lines 'log' 'SWING_', 'by=Blackmoss the Fetid', 'to=Rare')
        # 30 yards at the speed of a running enemy.
        Check 'He reaches the hunter' $(if ($blow) { $blow.At - $shot.At -le 15 } elseif ($comes) { $false }) $(if ($blow) { '{0:0.0} s after the arrow' -f ($blow.At - $shot.At) } else { 'never' })
        $until = if ($blow) { $blow.At } elseif ($comes) { $comes.To }
        $health = @(Lines 'enemy' | Where-Object { $_.At -gt $shot.At + 0.6 -and $_.At -le $until } | ForEach-Object { $_.F.health })
        $start = (Held 'enemy' ($shot.At + 0.6)).F.health
        $calm = @(Lines 'combat' 'on=0' | Where-Object { $_.At -gt $shot.At + 1 -and $_.At -le $until })
        Check 'He does not heal on the way' $(if ($until -and $start) { !@($health | Where-Object { $_ -gt $start }).Count }) "$start% after the arrow"
        Check 'The fight goes on' $(if ($until) { !$calm.Count })
    }
}
