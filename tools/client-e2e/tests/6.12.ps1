# 6.12 An attack puts the character in combat: the swords in the portrait, no logout, and both over after the fight.
$enemy = 'Venture Co. Logger'
@{
    Account = 'tester5'; Character = 'Brawler'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 1; x = 1158; y = -314; radius = 5; fix = 'The start place in content/testers must be the one 10 yards from a Logger that stands alone.' }
    Seconds = 220
    Patience = 30
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/logout'; F3 = '/cast Smite' }
    Watch = @{ log = $true; chat = $true; combat = $true; icon = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no Logger' } }
        # The character does not strike: then the client shows the swords for its own attack.
        @{ Keys = @('W:300', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = ''; by = "by=$enemy"; seconds = 40; setup = 'the Logger did not attack' } }
        # The first blow can come during the loading screen, long before the first key.
        @{ Keys = @('F6'); Every = 2500; Observe = @{ name = 'refused'; cond = 'error'; text = 'logout'; seconds = 20 } }
        @{ Keys = @('F3', 'F7'); Every = 2600; Observe = @{ name = 'kill'; cond = 'over'; seconds = 60; setup = 'the Logger did not die' } }
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'wait'; wait = 7; seconds = 10 } }
    )
    NotProven = 'The red glow around the portrait', 'That the logout works after the fight: the runner does that itself, outside the test'
    Problem = {
        if (@(Lines 'combat' 'on=1' | Where-Object { $met = First (Lines 'met' 'select'); $met -and $_.At -lt $met.At }).Count) { 'the fight had begun before the test' }
        else { OtherAttacker 'Venture Co. Logger' }
    }
    Judge = {
        $blow = First @(Lines 'log' 'by=Venture Co. Logger')
        if (!$blow) { return }
        $on = First (Lines 'icon' 'on=1')
        Check 'The swords appear with the first blow' $(if ($on) { $on.At -le $blow.At + 0.5 } elseif ($finished.At -ge $blow.At + 1) { $false }) $(if ($on) { '{0:0.0} s after the first blow' -f ($on.At - $blow.At) } else { 'never' })
        $no = First @(@(Lines 'error' 'logout') + @(Lines 'chat' 'logout') | Where-Object At -gt $blow.At)
        Check 'The logout is refused' $(if ($no) { $true } elseif ($timeouts -contains 'refused' -and $Packets -match 'CMSG_LOGOUT_REQUEST') { $false }) $(if ($no) { $no.Text } elseif ($Packets -match 'CMSG_LOGOUT_REQUEST') { 'no refusal' } else { 'the server got no request' })
        $dead = First (Lines 'enemy' 'dead=1')
        $off = First @(Lines 'icon' 'on=0' | Where-Object { $on -and $_.At -gt $on.At })
        $seen = $dead -and $finished.At -ge $dead.At + 6
        Check 'The swords go away after the fight' $(if ($on -and $dead -and $off) { $off.At -ge $dead.At - 0.5 -and $off.At -le $dead.At + 6 } elseif ($on -and $seen) { $false }) $(if ($off -and $dead) { '{0:0.0} s after its death' -f ($off.At - $dead.At) } else { 'not seen' })
    }
}
