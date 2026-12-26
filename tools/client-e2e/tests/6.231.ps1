# 6.231 Seal of Blood: holy damage with every blow, a tenth of it back on the paladin. Seal of Vengeance: Holy Vengeance up to five,
# and the Judgement counts them.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Commander'; NeedsCommit = '09029298'
    Seconds = 550
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; auras = $true; own = $true; markStacks = 'Holy Vengeance'; cast = $true; enemy = $enemy }
    Steps = @(
        # The seals and the Judgements cost about 2000, and an earlier test can have spent that. It comes back with 7.5 per second.
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'rested'; mana = 2000; seconds = 290; setup = 'too little mana' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('6'); Every = 1700; Observe = @{ name = 'blood'; cond = 'buff'; who = 'player'; spell = 'Seal of Blood'; seconds = 15; setup = 'no Seal of Blood' } }
        # Attack has no range that the client can tell. Until a blow lands.
        @{ Keys = @('F7'); Every = 1300; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Commander'; seconds = 40; setup = 'no blow on the dummy' } }
        # The seal lasts 30 seconds.
        @{ Keys = @('6', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7'); Every = 1700; Observe = @{ name = 'bleed'; cond = 'wait'; wait = 24; seconds = 27 } }
        @{ Keys = @('5'); Every = 1700; Observe = @{ name = 'vengeance'; cond = 'buff'; who = 'player'; spell = 'Seal of Vengeance'; seconds = 15; setup = 'no Seal of Vengeance' } }
        @{ Keys = @('F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', '5'); Every = 1700; Observe = @{ name = 'one'; cond = 'stacks'; who = 'target'; spell = 'Holy Vengeance'; count = 1; seconds = 60 } }
        @{ Keys = @('7', '7', '5'); Every = 1700; Observe = @{ name = 'judge one'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Judgement'; by = 'by=Commander'; seconds = 25 } }
        # Whether the Judgement uses the seal up is not judged here: it is put on again.
        @{ Keys = @('5', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7', 'F7'); Every = 1700; Observe = @{ name = 'five'; cond = 'stacks'; who = 'target'; spell = 'Holy Vengeance'; count = 5; seconds = 100 } }
        @{ Keys = @('7', '7', '5'); Every = 1700; Observe = @{ name = 'judge five'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Judgement'; by = 'by=Commander'; seconds = 25 } }
        @{ Keys = @('F7'); Every = 1700; Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The damage that Holy Vengeance does every 3 seconds'
    Judge = {
        $bleed = Step 'bleed'
        if ($bleed) {
            $seal = @(Lines 'log' 'SPELL_DAMAGE;spell=Seal of Blood', 'by=Commander', 'to=Theramore Combat Dummy' | Where-Object At -le $bleed.To)
            $swings = @(Lines 'log' 'SWING_DAMAGE', 'by=Commander' | Where-Object At -le $bleed.To).Count
            Check 'Seal of Blood adds damage to every blow' $(if ($swings -ge 4) { [math]::Abs($swings - $seal.Count) -le 1 }) "$($seal.Count) times with $swings blows"
            $dealt = [int] ($seal | ForEach-Object { $_.F.amount } | Measure-Object -Sum).Sum
            $lost = (First (Lines 'own')).F.health - (Held 'own' $bleed.To).F.health
            Check 'and costs a tenth of that in health' $(if ($dealt -ge 200) { [math]::Abs($lost / $dealt - 0.1) -le 0.025 }) "$lost health for $dealt damage"
        }
        $new = Step 'vengeance'
        if ($new) {
            $worn = "$((Held 'buffs' ($new.To + 0.5)).F.names)"
            Check 'Seal of Vengeance takes the place of Seal of Blood' $(if ($new.Met) { $worn -match 'Seal of Vengeance' -and $worn -notmatch 'Seal of Blood' }) $worn
        }
        $five = Step 'five'
        $most = [int] (Lines 'markstacks' | ForEach-Object { $_.F.now } | Measure-Object -Maximum).Maximum
        Check 'Holy Vengeance grows to five' $(if ($five) { $five.Met } elseif ($timeouts -contains 'one') { $false }) "$most"
        # It counts as magic, so a critical one does half as much again.
        $blows = @('judge one', 'judge five' | ForEach-Object { $step = Step $_
            if ($step.Met) {
                $hit = First @(Lines 'log' 'SPELL_DAMAGE;spell=Judgement', 'to=Theramore Combat Dummy' | Where-Object At -ge $step.From)
                [pscustomobject]@{ Stacks = (Held 'markstacks' ($hit.At - 0.05)).F.now; Plain = $hit.F.amount / $(if ($hit.F.crit) { 1.5 } else { 1 }) }
            } })
        # The combat log names it Judgement and not Judgement of Vengeance (D-52), which is not judged here.
        # Each application counts once, so five do five times what one does.
        Check 'The Judgement does as many times more' $(if ($blows.Count -eq 2 -and $blows[0].Stacks -in 1, 2, 3 -and $blows[1].Stacks -eq 5) {
            $want = 5 / $blows[0].Stacks; $is = $blows[1].Plain / $blows[0].Plain; $is -ge 0.8 * $want -and $is -le 1.2 * $want
        }) (($blows | ForEach-Object { "$($_.Plain) with $($_.Stacks)" }) -join ', ')
    }
}
