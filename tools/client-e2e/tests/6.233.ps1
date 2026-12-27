# 6.233 Unleashed Rage: a critical blow of the shaman gives attack power to the shaman and to the companion.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester28'; Character = 'Rager'; NeedsCommit = '3cd9f971'
    Seconds = 210
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Captain'; F7 = '/stopattack'; F8 = '/startattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; auras = $true; petBuffs = $true; sheet = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F8'); Every = 2500; Observe = @{ name = 'rage'; cond = 'buff'; who = 'player'; spell = 'Unleashed Rage'; seconds = 90 } }
        @{ Keys = @(); Observe = @{ name = 'both'; cond = 'buff'; who = 'pet'; spell = 'Unleashed Rage'; seconds = 4 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'over'; cond = 'faded'; who = 'player'; spell = 'Unleashed Rage'; seconds = 18 } }
    )
    NotProven = 'The other players of a group'
    Judge = {
        $rage = Step 'rage'; $both = Step 'both'; $over = Step 'over'
        if (!$rage) { return }
        $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Rager')
        $crits = @($blows | Where-Object { $_.F.crit -eq 1 })
        Check 'A critical blow gives Unleashed Rage' $(if ($rage.Met) { $crits.Count -and $crits[0].At -le $rage.To + 0.3 } elseif (@($crits | Where-Object { $_.At -lt $rage.To - 1 }).Count) { $false }) "$($crits.Count) of $($blows.Count) blows critical"
        if (!$rage.Met) { return }
        if ($both) { Check 'also to the companion' $both.Met "$((Held 'petbuffs' $both.To).F.names)" }
        if ($over) {
            $last = Last @($crits | Where-Object { $_.At -le $over.To })
            $lasted = $over.To - $last.At
            Check 'for ten seconds' $(if ($over.Met) { $lasted -ge 9 -and $lasted -le 11.5 } else { $false }) ('{0:0.0} s after the last critical blow' -f $lasted)
        }
    }
}
