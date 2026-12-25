# 6.21 Sap from Stealth holds the wizard until a blow, is refused in the fight, and Gouge holds it as well.
$enemy = 'Defias Rogue Wizard'
$walk = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Range 3 -Full 90)
@{
    Account = 'tester4'; Character = 'Sapper'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 0; x = -9210.5; y = -1029; radius = 5; fix = 'The start place in content/testers must be the one 17 yards behind wizard 81176.' }
    Seconds = 400
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack' }
    Watch = @{ log = $true; cast = $true; marks = $true; auras = $true; combat = $true; plates = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'stealth'; cond = 'buff'; who = 'player'; spell = 'Stealth'; seconds = 30; setup = 'no Stealth' } }
    ) + $walk + @(
        @{ Keys = @('3'); Every = 1200; Observe = @{ name = 'sap'; cond = 'debuff'; who = 'target'; spell = 'Sap'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'still'; cond = 'wait'; wait = 5; seconds = 8 } }
        @{ Keys = @('F7'); Every = 900; Observe = @{ name = 'wake'; cond = 'log'; kind = 'SWING_DAMAGE'; by = 'by=Sapper'; seconds = 15; setup = 'no blow on the wizard' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'fights'; cond = 'log'; kind = ''; by = "by=$enemy"; seconds = 12 } }
        @{ Keys = @('3'); Every = 1300; Observe = @{ name = 'again'; cond = 'error'; text = ''; seconds = 6 } }
        # Gouge stops the own swing; the wizard must have its face to the rogue.
        @{ Keys = @('F8', '4'); Every = 600; Observe = @{ name = 'gouge'; cond = 'debuff'; who = 'target'; spell = 'Gouge'; seconds = 25 } }
        # The runner needs a second for the next key, and Gouge lasts 4.
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'quiet'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F7'); Every = 700; Observe = @{ name = 'slap'; cond = 'log'; kind = 'SWING_DAMAGE'; by = 'by=Sapper'; seconds = 8 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'That the wizard stands still: an add-on cannot read its place. Compare the pictures', 'How long Sap lasts without a blow'
    Problem = {
        $sap = First (Lines 'step' 'sap')
        $missed = First (Lines 'log' 'SPELL_MISSED;spell=Sap')
        if ($sap -and @(Lines 'combat' 'on=1' | Where-Object At -lt $sap.At).Count) { 'the wizard saw the rogue before Sap' }
        elseif ($missed) { "Sap missed ($($missed.F.how))" }
        else { OtherAttacker 'Defias Rogue Wizard' }
    }
    Judge = {
        # The hold lasts until the first own blow, and the wizard does nothing meanwhile.
        $held = {
            param($spell, $least)
            $mark = Carried 'marks' $spell
            $errors = (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', '
            Check "$spell shows on the wizard" $(if ($mark) { $true } elseif (@(Lines 'cast' "succeeded;spell=$spell").Count -and !@(Lines 'log' "SPELL_MISSED;spell=$spell").Count) { $false }) $(if ($mark) { "at $($mark.From) s" } else { "never; $errors" })
            if (!$mark) { return }
            $blow = First @(Lines 'log' 'SWING_DAMAGE', 'by=Sapper' | Where-Object At -gt ($mark.From + 0.1))
            $end = @(@($blow.At, $mark.To, $finished.At) | Where-Object { $_ } | Sort-Object)[0]
            # A Frostbolt that was already in the air may still land.
            $acts = @(Lines 'log' 'by=Defias Rogue Wizard' | Where-Object { $_.At -gt $mark.From + $(if ($_.Text -match 'Frostbolt') { 1 } else { 0.2 }) -and $_.At -lt $end - 0.1 -and $_.Text -match '_(DAMAGE|MISSED)' })
            Check "The wizard does nothing during $spell" $(if ($acts.Count) { $false } elseif ($end - $mark.From -ge $least) { $true }) ('{0} blows in {1:0.0} s' -f $acts.Count, ($end - $mark.From))
            $late = if ($blow -and $mark.To) { $mark.To - $blow.At }
            $own = $mark.To -and (!$blow -or $late -lt -0.4)
            # Gouge ends by itself after 4 seconds.
            Check "A blow ends $spell" $(if ($own) { if ($spell -eq 'Sap') { $false } } elseif ($null -ne $late) { $late -le 0.8 } elseif ($blow -and $finished.At -ge $blow.At + 1) { $false }) $(if ($own) { 'it ended before the blow' } elseif ($null -ne $late) { '{0:0.0} s after the blow' -f $late } else { 'it did not end' })
        }
        # The client itself refuses Sap when the server has not told it that the character is in Stealth (D-29).
        $sap = First (Lines 'step' 'sap'); $later = First @(@(Lines 'step' 'still') + @(Lines 'step' 'again'))
        if ($sap) {
            $no = First @(Lines 'error' 'stealth mode' | Where-Object { $_.At -ge $sap.At -and (!$later -or $_.At -lt $later.At) })
            $buffs = if ($no) { Last @(Lines 'buffs' | Where-Object At -le $no.At) }
            $hidden = $buffs -and ($buffs.F.names -split '/') -contains 'Stealth'
            Check 'Sap can be used in Stealth' $(if ($no) { if ($hidden) { $false } } elseif (@(Lines 'cast' 'succeeded;spell=Sap').Count) { $true }) $(if ($no) { "$($no.Text) Buffs: $($buffs.F.names)" } else { 'not refused' })
        }
        & $held 'Sap' 4
        $wake = First (Lines 'met' 'wake')
        $fights = First @(Lines 'log' 'by=Defias Rogue Wizard' | Where-Object { $wake -and $_.At -ge $wake.At - 0.1 })
        Check 'It fights after the blow' $(if ($fights) { $true } elseif ($timeouts -contains 'fights') { $false }) $(if ($fights) { '{0:0.0} s after it' -f ($fights.At - $wake.At) } else { 'it does nothing' })
        $again = First (Lines 'step' 'again')
        if ($again) {
            $twice = First @(Lines 'marks' 'Sap' | Where-Object At -gt ($again.At + 0.5))
            $no = First @(Lines 'error' | Where-Object { $_.At -ge $again.At -and $_.Text -match 'stealth|combat' })
            Check 'Sap is refused in the fight' $(if ($twice) { $false } elseif ($no) { $true }) $(if ($twice) { 'Sap landed' } elseif ($no) { $no.Text } else { (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ' })
        } else { Check 'Sap is refused in the fight' $null 'not tried' }
        & $held 'Gouge' 1.5
    }
}
