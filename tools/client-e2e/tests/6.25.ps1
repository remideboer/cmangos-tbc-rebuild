# 6.25 Kick: the wizard shows a cast bar and does not strike during the cast; Kick stops it and locks Frostbolt for 5 seconds.
@{
    Account = 'tester4'; Character = 'Kicker'; NeedsCommit = 'f9afd9f6'
    Seconds = 260
    Patience = 30
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; cast = $true; enemyCast = $true; auras = $true; position = $true; plates = $true; near = $true; melee = 2; own = $true; enemy = 'Defias Rogue Wizard' }
    Steps = @(
        # Beyond 41 yards nothing is selected; A turns to the left until an enemy of that name is in front.
        @{ Keys = @('F9', 'A:150'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = 'Defias Rogue Wizard'; full = 0; seconds = 50; clear = 'F9'; setup = 'no wizard' } }
        @{ Keys = @('W:400'); Every = 800; Observe = @{ name = 'closer'; cond = 'view'; seconds = 30; setup = 'the wizard did not come into view' } }
        @{ Keys = @('A:100'); Every = 900; After = 1800; Observe = @{ name = 'turn'; cond = 'ahead'; seconds = 40; setup = 'could not turn to the wizard' } }
        @{ Keys = @('W:250'); Every = 500; Observe = @{ name = 'near'; cond = 'near'; seconds = 30; setup = 'could not walk up to the wizard' } }
        @{ Keys = @('A:100'); Every = 900; After = 1800; Observe = @{ name = 'face'; cond = 'ahead'; seconds = 40; setup = 'could not turn to the wizard from nearby' } }
        # Button 2, Kick, has melee range.
        @{ Keys = @('W:150'); Every = 500; Observe = @{ name = 'melee'; cond = 'reach'; range = 2; seconds = 30; setup = 'the wizard did not come within the range of Kick' } }
        # At least 1.6 of the 3 seconds left: the runner needs up to a second to press the key.
        @{ Keys = @(); Observe = @{ name = 'cast'; cond = 'casting'; spell = 'Frostbolt'; left = 1.6; seconds = 40 } }
        @{ Keys = @('2'); Every = 300; Observe = @{ name = 'kick'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Kick'; by = 'by=Kicker'; seconds = 4 } }
        @{ Keys = @('F7'); Every = 2000; Observe = @{ name = 'watch'; cond = 'wait'; wait = 6.5; seconds = 9 } }
        # Not judged: a dead wizard lets the character log out.
        @{ Keys = @('F7', '2'); Every = 1500; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'That the wizard does not walk during the cast: an add-on cannot read its place. Compare the pictures of "cast" and "kick"',
        'The look of the cast bar; the test only knows that it is visible'
    Problem = {
        $other = OtherAttacker 'Defias Rogue Wizard'
        $kick = First (Lines 'log' 'SPELL_', 'spell=Kick', 'by=Kicker')
        $before = Last @(Lines 'enemycast' | Where-Object { $kick -and $_.At -le $kick.At - 0.05 })
        $last = Last @(Lines 'enemycast' 'spell=Frostbolt' | Where-Object { $kick -and $_.At -le $kick.At })
        if ($other) { $other }
        elseif ($timeouts -contains 'cast' -and !@(Lines 'log' 'spell=Frostbolt', 'to=Kicker').Count) { 'the wizard cast no Frostbolt' }
        elseif ($timeouts -contains 'kick' -and !$kick) { 'Kick was not used: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
        elseif ($kick -and $kick.Text -like 'SPELL_MISSED*') { "Kick missed ($($kick.F.how))" }
        elseif ($kick -and $before -and $before.F.spell -ne 'Frostbolt') { 'Kick came outside a cast' }
        elseif ($kick -and $last -and $kick.At - $last.At -gt 2.9) { 'Kick came at the very end of the cast' }
    }
    Judge = {
        $bars = @(Lines 'enemycast')
        $bolts = @(Lines 'log' 'spell=Frostbolt', 'by=Defias Rogue Wizard' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $shown = First @($bars | Where-Object { $_.F.spell -eq 'Frostbolt' -and $_.F.bar -eq 1 })
        Check 'The wizard shows a cast bar' $(if ($shown) { $true } elseif ($bolts.Count) { $false }) $(if ($shown) { "Frostbolt at $($shown.At) s" } else { "$($bolts.Count) Frostbolts without a bar" })
        # The casts: from the first line with the spell to the first one without.
        $casts = @(); $open = $null
        foreach ($bar in $bars) {
            if ($bar.F.spell -eq 'Frostbolt') { if (!$open) { $open = $bar.At } }
            elseif ($open) { $casts += [pscustomobject]@{ From = $open; To = $bar.At }; $open = $null }
        }
        $swings = @(Lines 'log' 'SWING_', 'by=Defias Rogue Wizard', 'to=Kicker')
        $struck = @($swings | Where-Object { $at = $_.At; @($casts | Where-Object { $at -gt $_.From + 0.15 -and $at -lt $_.To - 0.1 }).Count })
        Check 'It does not strike during a cast' $(if ($struck.Count) { $false } elseif (@($casts | Where-Object { $_.To - $_.From -ge 1 }).Count) { $true }) "$($struck.Count) blows in $($casts.Count) casts"
        $kick = First (Lines 'log' 'SPELL_DAMAGE', 'spell=Kick', 'by=Kicker')
        if (!$kick) { Check 'Kick stops the cast' $null 'no Kick landed'; return }
        $gone = First @($bars | Where-Object { $_.At -ge $kick.At - 0.05 -and $_.F.spell -ne 'Frostbolt' })
        Check 'Kick stops the cast' ([bool] ($gone -and $gone.At - $kick.At -le 0.6)) $(if ($gone) { '{0:0.0} s after Kick' -f ($gone.At - $kick.At) } else { 'the bar went on' })
        $seen = $finished -and $finished.At - $kick.At -ge 5
        $next = First @($bars | Where-Object { $gone -and $_.At -gt $gone.At -and $_.F.spell -eq 'Frostbolt' })
        # A bolt of the cast before can still be on its way.
        $bolt = First @($bolts | Where-Object { $_.At -gt $kick.At + 0.6 -and $_.At -lt $kick.At + 4.7 })
        Check 'No Frostbolt for 5 seconds' $(if ($bolt -or ($next -and $next.At - $kick.At -lt 4.7)) { $false } elseif ($next -or $seen) { $true }) $(if ($bolt) { 'hit {0:0.0} s after Kick' -f ($bolt.At - $kick.At) } elseif ($next) { 'next cast {0:0.0} s after Kick' -f ($next.At - $kick.At) } else { 'no other cast' })
        $blow = First @($swings | Where-Object { $_.At -gt $kick.At -and $_.At -lt $kick.At + 5 })
        $dead = @(Lines 'enemy' 'dead=1' | Where-Object At -lt ($kick.At + 5)).Count
        Check 'The wizard strikes meanwhile' $(if ($blow) { $true } elseif ($seen -and !$dead) { $false }) $(if ($blow) { '{0:0.0} s after Kick' -f ($blow.At - $kick.At) } else { 'no blow' })
    }
}
