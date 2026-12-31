# 7.7 When Fenrus dies Arugal comes and calls, and after a flash of light four voidwalkers stand there.
# They walk the stairs and leave a character of level 70 alone. Holy Wrath strikes every demon within 20 yards; then they come and die.
$enemy = 'Fenrus the Devourer'; $walker = "Arugal's Voidwalker"
@{
    Account = 'tester23'; Character = 'Wolfslayer'; NeedsCommit = '4f24308a'
    Place = @{ map = 33; x = -145; y = 2171.4; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 320
    Patience = 5 # the walkers stay in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F6 = "/target $walker"; F8 = "/target $walker`n/cast Exorcism`n/startattack"; F10 = "/cleartarget`n/targetenemy"; F7 = "/target $enemy`n/startattack"; F9 = "/target $enemy" }
    Watch = @{ log = $true; said = $true; deaths = $true; own = $true; who = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; setup = 'no Fenrus with full health' } }
        @{ Keys = @('W:300', 'F7'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 30; setup = 'no blow on Fenrus' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fall'; cond = 'death'; unit = $enemy; seconds = 90; setup = 'Fenrus did not die' } }
        @{ Keys = @(); Observe = @{ name = 'call'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F6'); Every = 900; Observe = @{ name = 'walkers'; cond = 'unit'; who = 'target'; unit = $walker; seconds = 25 } }
        @{ Keys = @('2'); Every = 1500; Observe = @{ name = 'hit'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Holy Wrath'; to = "to=$walker"; seconds = 15; setup = 'Holy Wrath struck no voidwalker' } }
        # One that Holy Wrath missed walks down the stairs and is back after some eighty seconds (round 28). The spell is ready again after a
        # minute, so it is used twice more. The nearest enemy is no good target: in round 29 that was a wolf on the other side of the wall.
        # One that walks the stairs is in no fight, so nobody walks to it: Exorcism, 30 yards, brings it here (round 31).
        @{ Toward = @($walker); Keys = @('2', 'F8', 'A:250'); Every = 1200; Observe = @{ name = 'kill'; cond = 'wait'; wait = 130; seconds = 132 } }
        # Once around: a voidwalker behind the player lives too.
        @{ Keys = @('F10', 'A:250'); Every = 600; Observe = @{ name = 'left'; cond = 'wait'; wait = 12; seconds = 14 } }
    )
    NotProven = 'How Arugal comes and goes, and the flash of light; see the pictures'
    Judge = {
        $enemy = 'Fenrus the Devourer'; $walker = "Arugal's Voidwalker"
        $death = First (Lines 'death' $enemy); $call = Step 'call'; $there = Step 'walkers'; $left = Step 'left'
        if (!$death -or !$call) { return }
        $line = First (Lines 'said' 'by=Archmage Arugal', 'Who dares interfere with the Sons of Arugal?')
        Check 'Arugal calls' $(if ($line) { $line.At -ge $death.At - 1 } else { $false }) $(if ($line) { '{0:0.0} s after the death' -f ($line.At - $death.At) } else { 'not a word' })
        if (!$there) { Check 'Voidwalkers come' $null 'the script did not get there'; return }
        Check 'Voidwalkers come' $there.Met $(if ($there.Met) { '{0:0.0} s after the death' -f ($there.To - $death.At) } else { 'nobody to select' })
        if ($there.Met) { Check 'not before the flash' ($there.To - $death.At -ge 10) ('{0:0.0} s' -f ($there.To - $death.At)) }
        if (!$left) { return }
        $fallen = @(Lines 'death' $walker); $dead = $fallen.Count
        # Selected after the last one fell: that one lives, also when it is out of reach (round 30).
        $alive = @(Lines 'who' "name=$walker" | Where-Object { $dead -and $_.At -gt $fallen[-1].At }).Count
        # Fewer than four proves something only when nobody is left to kill.
        $more = $alive -or "$((Held 'who' $left.To).F.name)" -eq $walker -or @(Lines 'who' "name=$walker" | Where-Object { $_.At -ge $left.From -and $_.At -le $left.To }).Count
        Check 'Four of them' $(if ($dead -gt 4) { $false } elseif ($dead -eq 4) { $true } elseif ($dead -and !$more) { $false }) "$dead dead$(if ($dead -lt 4) { if ($more) { ', one or more left' } else { ', nobody left' } })"
    }
}
