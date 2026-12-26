# 6.240 Master of Subtlety: there in Stealth, and six seconds after it.
@{
    Account = 'tester13'; Character = 'Skulker'; NeedsCommit = '0cd5583a'
    Seconds = 80
    Patience = 30
    Helpers = @{ F3 = '/cancelaura Stealth' }
    Watch = @{ auras = $true; cast = $true }
    Steps = @(
        @{ Keys = @('2'); Every = 11000; Observe = @{ name = 'hide'; cond = 'buff'; who = 'player'; spell = 'Stealth'; seconds = 40; setup = 'no Stealth' } }
        # Longer than the six seconds: in Stealth it does not end.
        @{ Keys = @(); Observe = @{ name = 'hidden'; cond = 'wait'; wait = 8; seconds = 10 } }
        @{ Keys = @('F3'); Every = 1000; Observe = @{ name = 'seen'; cond = 'faded'; who = 'player'; spell = 'Stealth'; seconds = 8; setup = 'the rogue stays in Stealth' } }
        @{ Keys = @(); Observe = @{ name = 'ends'; cond = 'faded'; who = 'player'; spell = 'Master of Subtlety'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The ten percent more damage'
    Judge = {
        $stealth = First @(Spans 'buffs' 'Stealth'); $master = First @(Spans 'buffs' 'Master of Subtlety')
        if (!$stealth) { return }
        Check 'It comes with Stealth' ([bool] ($master -and $master.From - $stealth.From -le 1)) "$((Held 'buffs' ($stealth.From + 1)).F.names)"
        if (!$master) { return }
        Check 'It stays while hidden' $(if ($stealth.To) { !$master.To -or $master.To -gt $stealth.To - 0.1 }) $(if ($master.To) { '{0:0.0} s' -f ($master.To - $master.From) })
        $left = if ($master.To -and $stealth.To) { $master.To - $stealth.To }
        Check 'and six seconds after it' $(if ($null -ne $left) { [math]::Abs($left - 6) -le 0.8 } elseif ($timeouts -contains 'ends') { $false }) $(if ($null -ne $left) { '{0:0.0} s' -f $left } else { 'it stays' })
    }
}
