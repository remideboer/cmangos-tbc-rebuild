# 6.287 Talbuk Strike throws the paladin back and ends the cast of Holy Light.
$enemy = 'Talbuk Thorngrazer'
@{
    Account = 'tester12'; Character = 'Thornguard'; NeedsCommit = '6f19d4cb'
    Seconds = 200
    Patience = 5 # the talbuk stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/startattack'; F7 = '/stopattack' }
    Watch = @{ log = $true; cast = $true; own = $true; position = $true; bars = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 30; clear = 'F9'; setup = 'no talbuk' } }
        @{ Keys = @('W:400', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Thornguard'; seconds = 40; setup = 'no blow on the talbuk' } }
        @{ Keys = @('F7', '4'); Every = 500; Observe = @{ name = 'thrown'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Talbuk Strike'; by = "by=$enemy"; seconds = 100; setup = 'no Talbuk Strike in this fight' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The arc of the flight'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $enemy = $definition.Watch.enemy
        $end = Step 'end'
        $strike = First @(Lines 'log' 'spell=Talbuk Strike', "by=$enemy" | Where-Object { $_.Text -match '^SPELL_(DAMAGE|AURA)' })
        if (!$end -or !$strike) { return }
        $was = Held 'position' ($strike.At - 0.2); $is = Held 'position' $end.To
        # Nagrand is 5525 yards wide and 3683 high.
        $far = [math]::Sqrt([math]::Pow(($is.F.x - $was.F.x) / 1000000 * 5525, 2) + [math]::Pow(($is.F.y - $was.F.y) / 1000000 * 3683, 2))
        Check 'The paladin is thrown back' ($far -ge 3) ('{0:0.0} yards' -f $far)
        $bar = Held 'bars' ($strike.At - 0.15)
        if ("$($bar.F.spell)" -eq 'Holy Light' -and $bar.F.ends / 100 -gt $strike.At + 0.4) {
            $done = @(Lines 'cast' 'succeeded;spell=Holy Light' | Where-Object { [math]::Abs($_.At - $bar.F.ends / 100) -le 0.4 }).Count
            Check 'The cast of Holy Light ends' (!$done -and [bool] @(Lines 'cast' 'interrupted;spell=Holy Light' | Where-Object { [math]::Abs($_.At - $strike.At) -le 1 }).Count) "$done casts went on"
        } else { Check 'The cast of Holy Light ends' $null 'no cast was running' }
    }
}
