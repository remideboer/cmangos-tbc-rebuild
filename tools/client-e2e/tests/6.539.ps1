# 6.539 In the water a companion strikes everybody who strikes its player, and with the last enemy dead the fight is over (D-118).
# In round 33 the companion of 6.531 looked on: two murlocs came at once, the companion killed the first, and the player never struck. The
# server kept that corpse as the enemy of the player. Off the coast of Tirisfal three murlocs always swim together; at Crystal Lake they differ
# with every start of the world.
$friend = 'Lifeguard'
@{
    Account = 'tester40'; Character = 'Paddler'; NeedsCommit = '5f7a5966'
    Place = @{ map = 0; x = 2999.5; y = 172.5; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 120
    Patience = 30
    Casts = $false
    # The character starts with its face to the sea; turning to a murloc would spoil that.
    Facing = $false
    Helpers = @{ F2 = "/say .companion summon $friend" }
    Watch = @{ chat = $true; log = $true; ally = $friend; deaths = $true; combat = $true; place = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 8; seconds = 11 } }
        @{ Keys = @(); Observe = @{ name = 'attacked'; cond = 'fight'; seconds = 20; setup = 'no murloc attacked' } }
        # Straight out to sea. In round 35 ten yards were not enough: it still waded.
        @{ Keys = @('W:3500'); Every = 60000; Observe = @{ name = 'swim'; cond = 'wait'; wait = 5; seconds = 7 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'help'; cond = 'wait'; wait = 40; seconds = 43 } }
    )
    NotProven = 'An enemy that the companion cannot reach'
    Problem = {
        $help = Step 'help'
        if ($help -and (Held 'place' $help.From).F.swims -ne 1) { 'the character did not swim' }
        elseif ($help -and !@(Lines 'log' @('to=Paddler', 'by=Vile Fin') | Where-Object { $_.At -gt $help.From - 5 }).Count) { 'no murloc struck the player' }
    }
    Judge = {
        $help = Step 'help'
        if (!$help) { return }
        $struck = @(Lines 'log' @('to=Paddler', 'by=Vile Fin') | Where-Object { $_.At -gt $help.From -and $_.At -le $help.To })
        $blows = @(Lines 'ally' @('by=Lifeguard', 'to=Vile Fin') | Where-Object { $_.At -gt $help.From -and $_.At -le $help.To })
        $dead = @(Lines 'death' 'Vile Fin' | Where-Object { $_.At -gt $help.From -and $_.At -le $help.To })
        # How long the player is struck while the companion strikes nobody. It may have to swim to the next one first.
        $longest = 0.0; $since = $null; $before = $help.From
        foreach ($line in @($struck + $blows | Sort-Object At)) {
            if ($line.Kind -eq 'ally') { $since = $null; $before = $line.At; continue }
            if ($null -eq $since) { $since = [math]::Max($before, $line.At - 2) }
            $longest = [math]::Max($longest, $line.At - $since)
        }
        # With one murloc nothing is proven: the fault was about the second.
        $second = $dead.Count -ge 2 -or $dead.Count -eq 1 -and @($struck | Where-Object { $_.At -gt $dead[0].At + 0.5 }).Count
        Check 'The companion strikes the second murloc too' $(if ($longest -gt 10) { $false } elseif ($second) { $true }) ('{0} dead, {1} blows of the companion; the player was struck for {2:0.0} s without help' -f $dead.Count, $blows.Count, $longest)
        $ends = @($struck + $blows | Sort-Object At)
        $after = if ($ends.Count) { $ends[-1].At } else { $help.From }
        $over = First @(Lines 'combat' 'on=0' | Where-Object { $_.At -ge $after - 0.5 -and $_.At -le $help.To })
        # With blows until the end nothing can be said about the time after them.
        Check 'Afterwards the player is out of the fight' $(if ($over) { $true } elseif ($help.To - $after -gt 10) { $false }) $(if ($over) { '{0:0.0} s after the last blow' -f ($over.At - $after) } else { '{0:0.0} s after the last blow still in the fight' -f ($help.To - $after) })
    }
}
