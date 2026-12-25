# 6.148 An enemy that kills the companion goes on with the player, and keeps its wounds (D-32). The companion draws it; the mage
# hurts it once, so weakly that it stays with the companion.
$enemy = 'Starving Mountain Lion'
@{
    Account = 'tester12'; Character = 'Bereaved'; NeedsCommit = 'f558780f'
    Seconds = 330
    Patience = 5 # the lion fights on: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion Decoy'; F9 = "/target $enemy" }
    Watch = @{ log = $true; ally = 'Decoy'; victim = $true; pet = $true; deaths = $true; chat = $true; cast = $true; own = $true; combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 1; range = 1; seconds = 30; setup = 'no lion in range' } }
        # The companion has done more than the Fireball will.
        @{ Keys = @(); Observe = @{ name = 'worn down'; cond = 'low'; at = 95; seconds = 60; setup = 'the companion did not hurt the lion' } }
        @{ Keys = @('1'); Every = 1500; Observe = @{ name = 'fireball'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Fireball'; by = 'by=Bereaved'; seconds = 15; setup = 'Fireball did not hit' } }
        # The companion flees when it is low, sometimes so far that the lion gives up and it all begins again: hurt it in that fight too.
        @{ Keys = @('1'); Every = 12000; Observe = @{ name = 'fall'; cond = 'death'; unit = 'Decoy'; pet = $true; seconds = 130; setup = 'the companion did not fall' } }
        @{ Keys = @(); Observe = @{ name = 'mine'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; to = 'to=Bereaved'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 2.5; seconds = 4 } }
    )
    NotProven = 'More than one companion', 'A companion of a player in a group'
    Problem = {
        $fell = First @(@(Lines 'pet' 'name=Decoy;health=0') + @(Lines 'death' 'Decoy') | Sort-Object At)
        # The fight in which it fell.
        $start = Last @(Lines 'combat' 'on=0' | Where-Object { $fell -and $_.At -lt $fell.At - 0.3 })
        $fire = First @(Lines 'log' 'SPELL_DAMAGE;spell=Fireball', 'by=Bereaved' | Where-Object { !$start -or $_.At -gt $start.At })
        $victim = Last @(Lines 'victim' | Where-Object { $fell -and $_.At -lt $fell.At - 0.3 })
        $other = OtherAttacker 'Starving Mountain Lion'
        if ($other) { $other }
        elseif (!$fell) { 'the companion did not fall' }
        elseif (!$fire -or $fire.At -gt $fell.At) { 'the mage had not hurt the lion yet' }
        elseif ($victim -and $victim.F.name -eq 'Bereaved') { 'the lion left the companion before it fell' }
    }
    Judge = {
        $fell = First @(@(Lines 'pet' 'name=Decoy;health=0') + @(Lines 'death' 'Decoy') | Sort-Object At)
        if (!$fell) { return }
        $blow = First @(Lines 'log' 'SWING_', 'by=Starving Mountain Lion', 'to=Bereaved' | Where-Object At -ge $fell.At)
        $calm = First @(Lines 'combat' | Where-Object { $_.F.on -eq 0 -and $_.At -ge $fell.At -and (!$blow -or $_.At -lt $blow.At) })
        Check 'The lion attacks the player' $(if ($blow) { $true } elseif ($calm -or $finished.At - $fell.At -ge 20) { $false }) $(if ($blow) { '{0:0.0} s after the companion fell' -f ($blow.At - $fell.At) } else { 'never' })
        Check 'The fight does not end in between' $(if ($calm) { $false } elseif ($blow) { $true }) $(if ($calm) { "it ended at $($calm.At) s" })
        $until = if ($blow) { $blow.At + 1 } else { $finished.At }
        $then = Last @(Lines 'enemy' 'dead=0' | Where-Object At -le $fell.At)
        $most = (@(@($then) + @(Lines 'enemy' 'dead=0' | Where-Object { $_.At -gt $fell.At -and $_.At -le $until }) | Where-Object { $_ } | ForEach-Object { $_.F.health }) | Measure-Object -Maximum).Maximum
        Check 'The lion keeps its wounds' $(if (!$then) { $null } elseif ($most -gt $then.F.health + 2) { $false } elseif ($blow) { $true }) "$($then.F.health)% as the companion fell, at most $most% after it"
    }
}
