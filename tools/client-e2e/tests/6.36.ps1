# 6.36 Sunder Armor raises threat without damage: 300 in the table, times 0.8 in Battle Stance and 1.3 in Defensive Stance.
# At a practice dummy, which does no harm and is hated by nobody else.
$enemy = 'Theramore Combat Dummy'
$rage = @{ Keys = @('F7', 'F5', 'F7'); Every = 1500 }
$told = @{ cond = 'chat'; text = '. You '; seconds = 12; setup = 'no answer to .threat' }
@{
    Account = 'tester6'; Character = 'Bulwark'; NeedsCommit = 'a8938cba'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be between the practice dummies.' }
    Seconds = 330
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/say .threat'; F5 = '/cast Bloodrage' }
    Watch = @{ stance = $true; log = $true; cast = $true; chat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('4'); Every = 1500; Observe = @{ name = 'battle'; cond = 'stance'; form = 1; seconds = 20; setup = 'no Battle Stance' } }
        # The button lights up at 15 rage.
        $rage + @{ Observe = @{ name = 'rage'; cond = 'lit'; button = 2; seconds = 60; setup = 'no rage in Battle Stance' } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'quiet'; cond = 'wait'; wait = 2; seconds = 5 } }
        @{ Keys = @('F6'); Every = 4000; Observe = $told + @{ name = 'before battle' } }
        @{ Keys = @('2'); Every = 1500; Observe = @{ name = 'sunder battle'; cond = 'cast'; spell = 'Sunder Armor'; seconds = 8; setup = 'no Sunder Armor in Battle Stance' } }
        @{ Keys = @('F8', 'F6'); Every = 700; Observe = $told + @{ name = 'after battle' } }
        @{ Keys = @('5'); Every = 1500; Observe = @{ name = 'defensive'; cond = 'stance'; form = 2; seconds = 20; setup = 'no Defensive Stance' } }
        $rage + @{ Observe = @{ name = 'rage again'; cond = 'lit'; button = 2; seconds = 60; setup = 'no rage in Defensive Stance' } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'quiet again'; cond = 'wait'; wait = 2; seconds = 5 } }
        @{ Keys = @('F6'); Every = 4000; Observe = $told + @{ name = 'before defensive' } }
        @{ Keys = @('2'); Every = 1500; Observe = @{ name = 'sunder defensive'; cond = 'cast'; spell = 'Sunder Armor'; seconds = 8; setup = 'no Sunder Armor in Defensive Stance' } }
        @{ Keys = @('F8', 'F6'); Every = 700; Observe = $told + @{ name = 'after defensive' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'What the threat does to an enemy with two attackers', 'Defiance and Tactical Mastery'
    Problem = {
        foreach ($form in 1, 2) {
            $landed = @(Lines 'cast' 'succeeded;spell=Sunder Armor' | Where-Object { $at = $_.At; (Last @(Lines 'stance' | Where-Object At -le $at)).F.form -eq $form -and
                !@(Lines 'log' 'SPELL_MISSED;spell=Sunder Armor' | Where-Object { [math]::Abs($_.At - $at) -lt 0.7 }).Count })
            $around = foreach ($c in $landed) { $a = Last @(Threats | Where-Object At -lt $c.At); $b = First @(Threats | Where-Object At -gt $c.At); if ($a -and $b -and $b.Value -lt $a.Value) { $c } }
            if ($around) { 'the dummy started over during the measurement'; break }
            if (!$landed.Count) { "Sunder Armor did not land in $(@('', 'Battle', 'Defensive')[$form]) Stance"; break }
        }
    }
    Judge = {
        $readings = @(Threats)
        foreach ($stance in @{ Name = 'Battle'; Form = 1; Share = 0.8 }, @{ Name = 'Defensive'; Form = 2; Share = 1.3 }) {
            $found = $null
            for ($i = 1; $i -lt $readings.Count; $i++) {
                $a = $readings[$i - 1]; $b = $readings[$i]
                $casts = @(Lines 'cast' 'succeeded;spell=Sunder Armor' | Where-Object { $_.At -gt $a.At -and $_.At -le $b.At })
                $landed = $casts.Count - @(Lines 'log' 'SPELL_MISSED;spell=Sunder Armor' | Where-Object { $_.At -gt $a.At -and $_.At -le $b.At }).Count
                $worn = @(Last @(Lines 'stance' | Where-Object At -le $a.At)) + @(Lines 'stance' | Where-Object { $_.At -gt $a.At -and $_.At -le $b.At })
                if ($landed -gt 0 -and !@($worn | Where-Object { $_.F.form -ne $stance.Form }).Count) {
                    # Swings count as well, by the same share.
                    $found = ($b.Value - $a.Value - (Dealt $a.At $b.At) * $stance.Share) / $landed; break
                }
            }
            # Chat shows whole numbers.
            $want = 300 * $stance.Share
            Check "Sunder Armor in $($stance.Name) Stance: $want" $(if ($null -ne $found) { [math]::Abs($found - $want) -le 1.5 }) $(if ($null -ne $found) { '{0:0.0}' -f $found })
        }
    }
}
