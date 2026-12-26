# 6.240 Master of Subtlety: ten percent more damage in Stealth, and six seconds after it.
# The client does not show the buff itself (31665 has attribute 0x80); the damage in the character window does.
@{
    Account = 'tester13'; Character = 'Skulker'; NeedsCommit = '0cd5583a'
    Seconds = 80
    Patience = 30
    Helpers = @{ F3 = '/cancelaura Stealth' }
    Watch = @{ auras = $true; cast = $true; sheet = $true }
    Steps = @(
        @{ Keys = @('2'); Every = 11000; Observe = @{ name = 'hide'; cond = 'buff'; who = 'player'; spell = 'Stealth'; seconds = 40; setup = 'no Stealth' } }
        # Longer than the six seconds: in Stealth it does not end.
        @{ Keys = @(); Observe = @{ name = 'hidden'; cond = 'wait'; wait = 8; seconds = 10 } }
        @{ Keys = @('F3'); Every = 1000; Observe = @{ name = 'seen'; cond = 'faded'; who = 'player'; spell = 'Stealth'; seconds = 8; setup = 'the rogue stays in Stealth' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 9; seconds = 11 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'More damage with spells'
    Judge = {
        $stealth = First @(Spans 'buffs' 'Stealth')
        if (!$stealth) { return }
        $plain = (Held 'sheet' $stealth.From).F.high
        $more = First @(Lines 'sheet' | Where-Object { $_.At -ge $stealth.From -and $_.F.high -gt $plain })
        Check 'Stealth gives ten percent more damage' ([bool] ($more -and $more.At - $stealth.From -le 1 -and [math]::Abs($more.F.high / $plain - 1.1) -le 0.01)) $(if ($more) { "$plain to $($more.F.high)" } else { "stays $plain" })
        if (!$more) { return }
        $less = First @(Lines 'sheet' | Where-Object { $_.At -gt $more.At -and $_.F.high -lt $more.F.high })
        Check 'It stays while hidden' $(if ($stealth.To) { !$less -or $less.At -gt $stealth.To - 0.1 }) $(if ($less) { '{0:0.0} s' -f ($less.At - $more.At) })
        $left = if ($less -and $stealth.To) { $less.At - $stealth.To }
        Check 'and six seconds after it' $(if ($null -ne $left) { [math]::Abs($left - 6) -le 0.8 } elseif ($after = Step 'after') { if ($after.Met) { $false } }) $(if ($null -ne $left) { '{0:0.0} s' -f $left } else { 'it stays' })
    }
}
