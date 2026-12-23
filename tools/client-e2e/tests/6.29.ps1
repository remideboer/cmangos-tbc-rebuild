# 6.29 Sunder Armor of the Digger: a debuff that takes 90 armor per application, and the old armor comes back.
@{
    Account = 'tester5'; Character = 'Sundered'; NeedsCommit = '3ae64f82'
    Place = @{ map = 0; x = -5599.7; y = -3933.3; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Loading = 6 # the Digger comes by itself
    Seconds = 260
    Patience = 30
    # Setup only: without the aura a level 20 has less armor than one application takes, and the rest ends the fight.
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F6 = '/cast Devotion Aura'; F5 = '/cast Seal of Righteousness'
        F4 = '/cast Judgement'; F3 = '/cast Hammer of Justice' }
    Watch = @{ log = $true; cast = $true; auras = $true; own = $true; armor = 'Sunder Armor'; enemy = 'Stonesplinter Digger' }
    Steps = @(
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'aura'; cond = 'buff'; who = 'player'; spell = 'Devotion Aura'; seconds = 25; setup = 'no Devotion Aura' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = 'Stonesplinter Digger'; full = 0; seconds = 30; clear = 'F9'; setup = 'no Digger' } }
        @{ Keys = @('F7', 'F5', 'F7', 'F4'); Every = 1500; Observe = @{ name = 'sunder'; cond = 'debuff'; who = 'player'; spell = 'Sunder Armor'; seconds = 60; setup = 'no Sunder Armor within 60 s' } }
        @{ Keys = @('F7', 'F5', 'F3', 'F7', 'F4'); Every = 1500; Observe = @{ name = 'kill'; cond = 'over'; seconds = 75 } }
        # It lasts 30 seconds after the last application.
        @{ Keys = @(); Observe = @{ name = 'whole'; cond = 'clean'; who = 'player'; spell = 'Sunder Armor'; seconds = 35 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'The number on the icon: read from the client, not from the screen', 'What less armor does to the damage taken'
    Problem = { OtherAttacker 'Stonesplinter Digger' }
    Judge = {
        $on = Carried 'debuffs' 'Sunder Armor'
        Check 'Sunder Armor is among the debuffs' ([bool] $on) $(if ($on) { "at $($on.From) s" } else { 'never' })
        Check 'Sunder Armor is not among the buffs' $(if (@(Lines 'buffs' 'Sunder Armor').Count) { $false } elseif (@(Lines 'buffs').Count) { $true }) ((Lines 'buffs' | ForEach-Object { $_.F.names } | Select-Object -Unique) -join ' -> ')
        # Icon and armor can change a moment apart, so each stretch counts with the armor that it had longest.
        $states = @(Lines 'armor'); $stretches = @()
        for ($i = 0; $i -lt $states.Count; $i++) {
            $until = if ($i + 1 -lt $states.Count) { $states[$i + 1].At } elseif ($finished) { $finished.At } else { $states[$i].At }
            $s = $states[$i]; $length = $until - $s.At
            if ($stretches.Count -and $stretches[-1].Stacks -eq $s.F.stacks) {
                if ($length -gt $stretches[-1].Length) { $stretches[-1].Armor = $s.F.now; $stretches[-1].Length = $length }
            } else { $stretches += [pscustomobject]@{ Stacks = $s.F.stacks; Armor = $s.F.now; Length = $length } }
        }
        $first = First @($stretches | Where-Object { $_.Stacks -gt 0 })
        $before = if ($first) { $stretches[[array]::IndexOf($stretches, $first) - 1] }
        $told = ($stretches | ForEach-Object { "$($_.Stacks): $($_.Armor)" }) -join ', '
        # Armor does not go below 0, so an application on less than 90 tells nothing.
        $worn = @($stretches | Where-Object { $first -and $_.Stacks -gt 0 -and $_.Length -ge 0.3 -and $before.Armor -ge 90 * $_.Stacks })
        $wrong = @($worn | Where-Object { $_.Armor -ne $before.Armor - 90 * $_.Stacks }).Count
        Check 'Each application takes 90 armor' $(if ($wrong) { $false } elseif ($worn.Count) { $true }) "applications and armor: $told"
        $last = Last $stretches
        Check 'The old armor comes back' $(if ($first -and $last.Stacks -eq 0) { $last.Armor -eq $before.Armor }) $(if ($first) { "$($before.Armor) before, $($last.Armor) at the end" })
        $gone = First @(Lines 'debuffs' | Where-Object { $on -and $_.At -gt $on.From -and ($_.F.names -split '/') -notcontains 'Sunder Armor' })
        Check 'It ends by itself' $(if ($gone) { $true } elseif ($timeouts -contains 'whole') { $false }) $(if ($gone) { '{0:0.0} s after the first application' -f ($gone.At - $on.From) } else { 'still there' })
    }
}
