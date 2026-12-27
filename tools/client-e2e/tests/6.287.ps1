# 6.287 Talbuk Strike throws the paladin back and ends the cast of Holy Light.
$enemy = 'Talbuk Thorngrazer'
@{
    Account = 'tester12'; Character = 'Thornguard'; NeedsCommit = '6f19d4cb'
    Seconds = 300
    Patience = 5 # the talbuk stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F5 = '/cast Seal of Righteousness'; F6 = '/cast Judgement'; F8 = '/startattack'; F7 = '/stopattack'; F4 = '/cast Holy Light(Rank 1)' }
    Watch = @{ log = $true; cast = $true; own = $true; position = $true; bars = $true; enemy = $enemy; plates = $true }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Ahead) + @(
        # The talbuk walks on while the paladin comes nearer; Judgement brings it from 10 yards.
        # Its first blow is enough: with an own blow the paladin walks past it and stands with his back to it.
        @{ Keys = @('F5', 'F6', 'F6', 'F8', 'W:150'); Every = 1600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'the talbuk did not attack' } }
        # The first rank: a cast every three seconds until the strike comes takes all mana of the last one.
        @{ Keys = @('F7', 'F4'); Every = 500; Observe = @{ name = 'thrown'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Talbuk Strike'; by = "by=$enemy"; seconds = 100; setup = 'no Talbuk Strike in this fight' } }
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
