# 6.221 Four totems, one of each element; a second one of earth takes the place of the first.
@{
    Account = 'tester15'; Character = 'Totemic'; NeedsCommit = '6f19d4cb'
    Seconds = 80
    Patience = 5 # a totem may have woken the tiger: no logout, the client is closed
    Helpers = @{ F9 = '/stopattack' }
    Watch = @{ totems = $true; cast = $true; log = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 16 } }
        # Stoneskin, Searing, Healing Stream and Windfury Totem.
        @{ Keys = @('2', '3', '4', '5'); Every = 1700; Observe = @{ name = 'four'; cond = 'totems'; count = 4; seconds = 25 } }
        @{ Keys = @('9'); Every = 1700; Observe = @{ name = 'earth'; cond = 'totem'; slot = 2; starts = 'Earthbind Totem'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The look of the totems and of the clock on their icons'
    Problem = { OtherAttacker 'nobody' }
    Judge = {
        $four = Step 'four'
        if (!$four) { return }
        $first = Held 'totems' $four.To
        $seen = "$($first.F.names)"
        $names = @($seen -split '/')
        Check 'Four totems stand, one of each element' ($four.Met -and $names[0] -like 'Searing Totem*' -and $names[1] -like 'Stoneskin Totem*' -and
            $names[2] -like 'Healing Stream Totem*' -and $names[3] -like 'Windfury Totem*') $seen
        $earth = Step 'earth'; $end = Step 'end'
        if ($four.Met -and $earth) {
            $last = Held 'totems' $(if ($end) { $end.To } else { $earth.To })
            $now = @("$($last.F.names)" -split '/')
            Check 'Earthbind Totem takes the place of Stoneskin Totem' $earth.Met $last.F.names
            Check 'The other three stay' ($now[0] -eq $names[0] -and $now[2] -eq $names[2] -and $now[3] -eq $names[3]) $last.F.names
        }
    }
}
