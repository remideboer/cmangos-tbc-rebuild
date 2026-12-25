# 6.70 Who is attacked does not strike back by itself, also not after a spell; only an order to attack does that.
$enemy = 'Venture Co. Logger'
@{
    Account = 'tester8'; Character = 'Idler'; NeedsCommit = 'aec49411'
    Place = @{ map = 1; x = 1270.4; y = -190.3; radius = 5; fix = 'The start place in content/testers must be the one 10 yards from Logger 29476.' }
    Seconds = 210
    Patience = 5 # the Logger stays alive: no logout, the client is closed
    # Rank 1, because a good Fireball kills it. Selecting by name starts no attack.
    Helpers = @{ F9 = "/target $enemy"; F5 = '/cast Fireball(Rank 1)'; F7 = '/startattack' }
    Watch = @{ log = $true; cast = $true; combat = $true; icon = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 50; seconds = 30; clear = 'F9'; setup = 'no Logger' } }
        @{ Keys = @('W:300'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'the Logger did not attack' } }
        @{ Keys = @(); Observe = @{ name = 'idle'; cond = 'wait'; wait = 8; seconds = 11 } }
        @{ Keys = @('F5'); Every = 1200; Observe = @{ name = 'spell'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Fireball'; by = 'by=Idler'; seconds = 25; setup = 'Fireball did not land' } }
        @{ Keys = @(); Observe = @{ name = 'idle again'; cond = 'wait'; wait = 5; seconds = 8 } }
        # A blow needs the enemy within 60 degrees of straight ahead, less than Fireball: the character turns until it is.
        @{ Keys = @('F7', 'F7', 'A:150'); Every = 1200; Observe = @{ name = 'order'; cond = 'log'; kind = 'SWING_'; by = 'by=Idler'; seconds = 50 } }
    )
    NotProven = 'A right click on the enemy: the test uses /startattack, which asks the server for the same', 'The sword as a mouse pointer'
    Problem = { OtherAttacker 'Venture Co. Logger' }
    Judge = {
        $order = First (Lines 'step' 'order')
        $until = if ($order) { $order.At } else { $finished.At }
        $spell = First (Lines 'met' 'spell'); $waited = First (Lines 'met' 'idle' | Where-Object Text -eq 'idle')
        $mine = @(Lines 'log' 'SWING_', 'by=Idler' | Where-Object { $_.At -lt $until })
        $early = @($mine | Where-Object { !$spell -or $_.At -lt $spell.At })
        $blows = @(Lines 'log' 'SWING_', 'by=Venture Co. Logger' | Where-Object { $_.At -lt $until })
        Check 'No blow back while it is struck' $(if ($early.Count) { $false } elseif ($waited -and $blows.Count -ge 2) { $true }) "$($blows.Count) blows of the Logger, $($early.Count) back"
        $on = @(Lines 'combat' 'on=1' | Where-Object At -lt $until)
        Check 'It is in the fight all the same' $(if ($waited) { [bool] $on.Count }) $(if ($on.Count) { 'in the fight' } else { 'not in the fight' })
        $late = @($mine | Where-Object { $spell -and $_.At -ge $spell.At })
        Check 'Also not after a spell' $(if ($late.Count) { $false } elseif ($order) { $true }) "$($late.Count) back"
        $swing = First @(Lines 'log' 'SWING_', 'by=Idler' | Where-Object { $order -and $_.At -ge $order.At })
        # The server refuses every blow of a character that stands askew: that is the script, not the order.
        $stop = First (Lines 'timeout' 'order')
        $askew = @(Lines 'error' 'facing the wrong way' | Where-Object { $stop -and $_.At -ge $stop.At - 5 -and $_.At -le $stop.At }).Count
        Check 'It strikes when it is told to' $(if ($swing) { $true } elseif ($timeouts -contains 'order' -and !$askew) { $false }) $(if ($swing) { '{0:0.0} s later' -f ($swing.At - $order.At) } elseif ($askew) { 'it stood askew' } else { 'never' })
    }
}
