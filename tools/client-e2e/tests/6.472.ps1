# 6.472 Edwin VanCleef does not notice somebody behind the wall of his cabin, and does in front of the open side.
$enemy = 'Edwin VanCleef'
@{
    Account = 'tester29'; Character = 'Stowaway'; NeedsCommit = '781e3c10'
    Seconds = 110
    Patience = 5 # they fight on: no logout, the client is closed
    Casts = $false
    Watch = @{ log = $true; own = $true; combat = $true; position = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'quiet'; cond = 'wait'; wait = 30; seconds = 32 } }
        # Twenty yards along the side of the cabin, a quarter turn to the left, ten yards to the open side.
        @{ Keys = @('W:2900'); Every = 60000; Observe = @{ name = 'side'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('A:525', 'W:1400'); Every = 60000; Observe = @{ name = 'front'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; to = 'to=Stowaway'; seconds = 25; setup = 'VanCleef did not come; perhaps the walk went another way, see the pictures' } }
        @{ Keys = @(); Observe = @{ name = 'fight'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'That they walk around the wall and do not sink into the deck; see the pictures', 'That VanCleef notices the player at all, when he does not come: that is INCONCLUSIVE'
    Judge = {
        $quiet = Step 'quiet'; $front = Step 'front'; $fight = Step 'fight'
        if (!$quiet) { return }
        $who = { param($from, $to) @(Lines 'log' 'to=Stowaway' | Where-Object { $_.At -gt $from -and $_.At -le $to -and $_.F.by -ne 'Stowaway' } | ForEach-Object { $_.F.by } | Select-Object -Unique) }
        $early = & $who 0 $quiet.To
        $fought = @(Lines 'combat' 'on=1' | Where-Object { $_.At -le $quiet.To }).Count
        Check 'Nobody attacks behind the cabin' (!$early.Count -and !$fought) "$(if ($early.Count) { $early -join ', ' } elseif ($fought) { 'in a fight' } else { 'thirty seconds of rest' })"
        if (!$front -or !$fight) { return }
        $all = & $who $front.From $fight.To
        Check 'At the open side VanCleef attacks' $front.Met ($all -join ', ')
        Check 'and a guard of his' ($all -contains 'Defias Blackguard') ($all -join ', ')
    }
}
