# 6.311 Shamanistic Rage gives mana back with part of the blows.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Chainbolt'; NeedsCommit = 'a4fecdb1'
    Seconds = 130
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; auras = $true; rage = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'spend'; cond = 'wait'; wait = 8; seconds = 11 } }
        @{ Keys = @('F7'); Every = 1300; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Chainbolt'; seconds = 30; setup = 'no blow on the dummy' } }
        @{ Keys = @('6'); Every = 1700; Observe = @{ name = 'fury'; cond = 'buff'; who = 'player'; spell = 'Shamanistic Rage'; seconds = 12 } }
        @{ Keys = @('F7'); Every = 1300; Observe = @{ name = 'strike'; cond = 'faded'; who = 'player'; spell = 'Shamanistic Rage'; seconds = 20 } }
        @{ Keys = @('F7'); Every = 1300; Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'How much and how often'
    Judge = {
        $fury = Step 'fury'; $strike = Step 'strike'
        Check 'Shamanistic Rage is there' $(if ($fury) { $fury.Met }) "$((Held 'buffs' $fury.To).F.names)"
        if ($fury.Met -and $strike) {
            Check 'for 15 seconds' $(if ($strike.Met) { [math]::Abs($strike.To - $fury.To - 15) -le 1 } else { $false }) ('{0:0.0} s' -f ($strike.To - $fury.To))
            $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Chainbolt' | Where-Object { $_.At -gt $fury.To -and $_.At -le $strike.To })
            $gains = @(foreach ($blow in $blows) { $a = Held 'rage' ($blow.At - 0.3); $b = Held 'rage' ($blow.At + 0.4); if ($a -and $b) { $b.F.now - $a.F.now } })
            # Ordinary recovery in the fight is far less than this at once.
            $back = @($gains | Where-Object { $_ -ge 30 })
            Check 'Blows give mana back' $(if ($blows.Count -ge 5) { $back.Count -ge 1 }) "$($back.Count) of $($blows.Count) blows: $($gains -join ', ')"
        }
    }
}
