# 7.10 Archmage Arugal from a distance: a Void Bolt every 3 to 5 seconds, and after 22 seconds or later he jumps to another place.
# The priest starts in his room, on the ledge where he stands: 11 yards from him, 34 from both other places, in sight of all.
$enemy = 'Archmage Arugal'
@{
    Account = 'tester5'; Character = 'Shadowport'; NeedsCommit = '10280c0c'
    Place = @{ map = 33; x = -75.0; y = 2142.0; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 200
    Patience = 5 # he stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F6 = '/cast [target=player] Renew' }
    # Button 2 is Mind Control, 20 yards: only to tell near from far.
    Watch = @{ log = $true; cast = $true; combat = $true; plates = $true; bearing = $true; own = $true; melee = 2; caster = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; range = 2; seconds = 30; clear = 'F9'; setup = 'no Arugal in sight' } }
        # Smite rank 1, one hit or miss: he must live on.
        @{ Keys = @('1'); Every = 2800; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_'; by = 'by=Shadowport'; spell = 'spell=Smite'; seconds = 25; setup = 'Smite did not reach Arugal' } }
        # First roll after 22 to 26 seconds; one in three is the place where he stands, then a new roll after 10 to 15.
        # The client logs no line for his jump (spell attribute 0x100, do not log) and none for a finished bolt: the range shows it.
        @{ Keys = @('F6'); Every = 14000; Observe = @{ name = 'port'; cond = 'far'; range = 2; seconds = 90; setup = 'no teleport within 90 seconds: that can be chance' } }
        @{ Keys = @('F6'); Every = 14000; Observe = @{ name = 'after'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'Where he appears, the upper ledge or the stairs: only that it is more than 20 yards away', 'That he leaves the upper ledge after 2 seconds, unless he returns to his first place', 'The second jump from the stairs or his first place, after 48 to 55 seconds', 'Thundershock and Arugal''s Curse; see 7.11 and 7.12'
    Problem = { OtherAttacker 'Archmage Arugal' }
    Judge = {
        $bolt = 7588
        $pull = First (Lines 'combat' 'on=1')
        $starts = @(Lines 'caster' 'start;' | Where-Object { $_.F.id -eq $bolt })
        $landed = @(Lines 'log' 'spell=Void Bolt', 'by=Archmage Arugal' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $ranges = @(Lines 'melee')
        # The priest does not move, so from near to far is a jump.
        $moves = @(for ($i = 1; $i -lt $ranges.Count; $i++) { if ($pull -and $ranges[$i].At -gt $pull.At -and $ranges[$i].F.near -ne $ranges[$i - 1].F.near) { $ranges[$i] } })
        $port = First @($moves | Where-Object { $_.F.near -eq 0 })

        # Before the first jump, and at most 18 of them: after 22 bolts he has no mana left and walks.
        $calm = @($starts | Where-Object { !$port -or $_.At -lt $port.At } | Select-Object -First 18)
        $gaps = @(for ($i = 1; $i -lt $calm.Count; $i++) { $calm[$i].At - $calm[$i - 1].At })
        Check 'A Void Bolt every 3 to 5 s' $(if ($gaps.Count -ge 3) { !@($gaps | Where-Object { $_ -lt 2.7 -or $_ -gt 5.6 }).Count }) (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')
        $long = @(foreach ($start in $calm) {
            $hit = First @($landed | Where-Object At -gt $start.At)
            $next = First @($starts | Where-Object At -gt $start.At)
            if ($hit -and (!$next -or $hit.At -le $next.At + 0.1)) { $hit.At - $start.At }
        })
        Check 'Casting it takes 3 seconds' $(if ($long.Count) { !@($long | Where-Object { [math]::Abs($_ - 3) -gt 0.4 }).Count }) (($long | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')

        $wait = if ($port) { $port.At - $pull.At }
        Check 'He teleports, not before 22 s' $(if ($port) { $wait -ge 21.5 }) $(if ($port) { '{0:0.0} s after the pull, further than 20 yards away' -f $wait } else { 'not seen' })
        if (!$port) { return }
        # The upper ledge holds him 2 seconds, or a few times 2; the stairs at least 48.
        $back = First @($moves | Where-Object { $_.At -gt $port.At -and $_.F.near -eq 1 })
        if ($back) {
            $away = $back.At - $port.At
            Check 'He does not come back too soon' (($away -ge 1.7 -and $away -le 9) -or $away -ge 45) ('{0:0.0} s later' -f $away)
        }
        $running = Last @($starts | Where-Object At -lt ($port.At - 0.2))
        if ($running -and $port.At - $running.At -lt 2.6) {
            $new = First @($starts | Where-Object At -gt $port.At)
            $still = First @($landed | Where-Object { $_.At -gt $port.At + 0.1 -and (!$new -or $_.At -lt $new.At + 2) })
            Check 'The teleport stops the running Void Bolt' (!$still) $(if ($still) { 'it landed {0:0.0} s later' -f ($still.At - $port.At) })
        }
        $next = First @($starts | Where-Object At -gt $port.At)
        Check 'He goes on from the new place' $(if ($next) { $next.At - $port.At -le 7.5 } elseif ($starts.Count -and $finished.At - $port.At -gt 7.5) { $false }) $(if ($next) { 'Void Bolt {0:0.0} s later' -f ($next.At - $port.At) } else { 'no Void Bolt' })
    }
}
