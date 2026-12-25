# 7.11 Archmage Arugal from close by: Thundershock stuns for 5 seconds, once in 30. 7.12: Arugal's Curse makes a worgen of who is not
# his target. The companion strikes him and is his target; the player only stands there.
$enemy = 'Archmage Arugal'; $friend = 'Deckhand'
@{
    Account = 'tester13'; Character = 'Cursed'; NeedsCommit = '260a714d'
    Place = @{ map = 33; x = -71; y = 2154; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 200
    Patience = 5 # he stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = "/say .companion $friend"; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; said = $true; auras = $true; pet = $true; ally = $friend; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 20; clear = 'F9'; setup = 'no Arugal with full health' } }
        # He notices a level 70 at 5 yards.
        @{ Keys = @('W:200'); Every = 1500; Observe = @{ name = 'pull'; cond = 'ally'; to = "to=$enemy"; seconds = 30; setup = 'no fight with Arugal' } }
        @{ Keys = @(); Observe = @{ name = 'shock'; cond = 'debuff'; who = 'player'; spell = 'Thundershock'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 60; spare = $true; seconds = 64 } }
    )
    NotProven = 'The look of the worgen; see the pictures', 'The curse on the companion: an add-on cannot see that', 'That who is cursed can do nothing'
    Judge = {
        $pull = First (Lines 'ally' "to=Archmage Arugal")
        $shocks = @(Spans 'debuffs' 'Thundershock')
        $long = @($shocks | Where-Object To | ForEach-Object { $_.To - $_.From })
        Check 'Thundershock stuns for 5 seconds' $(if ($long.Count) { !@($long | Where-Object { [math]::Abs($_ - 5) -gt 0.7 }).Count } elseif ($pull -and !$shocks.Count -and $finished.At - $pull.At -gt 38) { $false }) (($long | ForEach-Object { '{0:0.0} s' -f $_ }) -join ', ')
        $gaps = @(for ($i = 1; $i -lt $shocks.Count; $i++) { $shocks[$i].From - $shocks[$i - 1].From })
        Check 'At most once in 30 seconds' $(if ($gaps.Count) { !@($gaps | Where-Object { $_ -lt 29.5 }).Count } elseif ($shocks.Count -and $finished.At - $shocks[0].From -gt 45) { $true }) $(if ($gaps.Count) { ($gaps | ForEach-Object { '{0:0.0} s' -f $_ }) -join ', ' } else { "$($shocks.Count) time" })
        $first = First $shocks
        $blows = @(Lines 'ally' 'by=Deckhand')
        # The companion strikes from the same place, so the shock reaches it as well.
        $during = @($blows | Where-Object { $first -and $_.At -gt $first.From + 0.5 -and $_.At -lt $first.From + 4.3 })
        Check 'The stunned companion does not strike' $(if ($during.Count) { $false } elseif ($first -and @($blows | Where-Object At -lt $first.From).Count) { $true }) "$($during.Count) blows"
        $word = First (Lines 'said' 'Release your rage!')
        Check 'He says "Release your rage!"' $(if ($word) { $true } elseif ($pull -and $finished.At - $pull.At -gt 60) { $false }) $(if ($word) { '{0:0.0} s after the pull' -f ($word.At - $pull.At) } else { 'not a word' })
        $curse = First @(Spans 'debuffs' "Arugal's Curse")
        $time = if ($curse -and $curse.To) { $curse.To - $curse.From }
        Check 'The curse lasts 10 seconds' $(if ($time) { [math]::Abs($time - 10) -le 1 }) $(if ($time) { '{0:0.0} s' -f $time } elseif ($word) { 'not on the player: the companion had it' } else { 'not seen' })
    }
}
