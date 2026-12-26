# 6.303 A companion takes over the changed action bar of its character. After O.7 and 6.303-preparation, with the world still running.
@{
    Account = 'tester12'; Character = 'Respec'; NeedsCommit = '30d9bca8'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion Shifter' }
    Watch = @{ chat = $true; petAuto = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'bar'; cond = 'petauto'; spell = 'Rejuvenation 1'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'That the arrangement of the pet bar is kept after a restart: it is not', 'A spell that is dragged on the pet bar'
    Judge = {
        $bar = "$((Held 'petauto' $finished.At).F.names)" -split '/'
        Check 'Rejuvenation is the first spell of the companion' $(if (Step 'bar') { $bar[0] -match '^Rejuvenation ' }) ($bar -join ', ')
        # O.7 took it off.
        Check 'The second is still off autocast' $(if ($bar.Count -ge 2) { $bar[1] -match ' 0$' }) "$($bar[1])"
        Check 'The others are on' $(if ($bar.Count -ge 4) { $bar[2] -match ' 1$' -and $bar[3] -match ' 1$' }) (($bar | Select-Object -Skip 2) -join ', ')
    }
}
