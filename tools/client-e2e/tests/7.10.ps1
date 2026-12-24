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
        @{ Keys = @('F6'); Every = 14000; Observe = @{ name = 'port'; cond = 'spelled'; ids = @(7586, 7587, 7136); seconds = 90; setup = 'no teleport within 90 seconds: that can be chance' } }
        @{ Keys = @('F6'); Every = 14000; Observe = @{ name = 'after'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'The exact place where he appears: only that it is more than 20 yards away', 'The second jump from the stairs or his first place, after 48 to 55 seconds', 'Thundershock and Arugal''s Curse; see 7.11 and 7.12'
    Problem = { OtherAttacker 'Archmage Arugal' }
    Judge = {
        $bolt = 7588; $home_ = 7586; $upper = 7587
        $pull = First (Lines 'combat' 'on=1')
        $done = @(Lines 'caster' 'success;'); $began = @(Lines 'caster' 'start;')
        $ports = @($done | Where-Object { $_.F.id -in $home_, $upper, 7136 })
        $port = First $ports
        $starts = @($began | Where-Object { $_.F.id -eq $bolt })
        $names = @{ 7586 = 'his first place'; 7587 = 'the upper ledge'; 7136 = 'the stairs' }

        # Before the first jump, and at most 18 of them: after 22 bolts he has no mana left and walks.
        $calm = @($starts | Where-Object { !$port -or $_.At -lt $port.At } | Select-Object -First 18)
        $gaps = @(for ($i = 1; $i -lt $calm.Count; $i++) { $calm[$i].At - $calm[$i - 1].At })
        Check 'A Void Bolt every 3 to 5 s' $(if ($gaps.Count -ge 3) { !@($gaps | Where-Object { $_ -lt 2.7 -or $_ -gt 5.6 }).Count }) (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')
        $long = @(foreach ($start in $calm) {
            $hit = First @($done | Where-Object { $_.F.id -eq $bolt -and $_.At -gt $start.At })
            $next = First @($starts | Where-Object At -gt $start.At)
            if ($hit -and (!$next -or $hit.At -le $next.At + 0.1) -and (!$port -or $hit.At -lt $port.At)) { $hit.At - $start.At }
        })
        Check 'Casting it takes 3 seconds' $(if ($long.Count) { !@($long | Where-Object { [math]::Abs($_ - 3) -gt 0.4 }).Count }) (($long | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')

        $wait = if ($port -and $pull) { $port.At - $pull.At }
        Check 'He teleports, not before 22 s' $(if ($wait) { $wait -ge 21.5 }) $(if ($wait) { '{0:0.0} s, to {1}' -f $wait, $names[$port.F.id] } else { 'not seen' })
        if (!$port) { return }
        Check 'The first time to another place' ($port.F.id -ne $home_) $names[$port.F.id]
        $ranges = @(Lines 'melee')
        $before = Last @($ranges | Where-Object At -le ($port.At - 0.3))
        $after = Last @($ranges | Where-Object At -le ($port.At + 1.5))
        Check 'He then stands far away' $(if ($before -and $before.F.near -eq 1) { $after.F.near -eq 0 }) $(if ($after) { "within 20 yards: $($after.F.near)" })

        $wrong = @(); $known = 0
        for ($i = 0; $i -lt $ports.Count; $i++) {
            $next = if ($i + 1 -lt $ports.Count) { $ports[$i + 1].At - $ports[$i].At }
            $left = $finished.At - $ports[$i].At
            if ($ports[$i].F.id -eq $upper) {
                # 2 to 2.2 seconds, and a quarter of a second to cast.
                if ($next) { $known++; if ($next -lt 1.7 -or $next -gt 3.2) { $wrong += 'left the upper ledge after {0:0.0} s' -f $next } }
                elseif ($left -gt 3.5) { $known++; $wrong += 'stayed on the upper ledge' }
            } elseif ($next) { $known++; if ($next -lt 45) { $wrong += 'left {0} after {1:0.0} s' -f $names[$ports[$i].F.id], $next } }
            elseif ($left -gt 3.5) { $known++ }
        }
        Check 'How long he stays: 2 s on the upper ledge, elsewhere longer' $(if ($known) { !$wrong.Count }) $(if ($wrong) { $wrong -join ', ' } else { ($ports | ForEach-Object { $names[$_.F.id] }) -join ', ' })

        $running = Last @($starts | Where-Object At -lt ($port.At - 0.2))
        if ($running -and $port.At - $running.At -lt 2.6) {
            $new = First @($starts | Where-Object At -gt $port.At)
            $still = @($done | Where-Object { $_.F.id -eq $bolt -and $_.At -gt $port.At -and (!$new -or $_.At -lt $new.At + 2) })
            Check 'The teleport stops the running Void Bolt' (!$still.Count) $(if ($still) { 'it was finished {0:0.0} s later' -f ($still[0].At - $port.At) })
        }
        $arrived = Last $ports
        $next = First @($starts | Where-Object At -gt $arrived.At)
        Check 'He goes on from the new place' $(if ($next) { $next.At - $arrived.At -le 5.5 } elseif ($starts.Count -and $finished.At - $arrived.At -gt 5.5) { $false }) $(if ($next) { 'Void Bolt {0:0.0} s later' -f ($next.At - $arrived.At) } else { 'no Void Bolt' })
    }
}
