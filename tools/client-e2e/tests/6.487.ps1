# 6.487 Divine Spirit makes the mana of a priest come back faster, and a fight without spells does not slow it down (D-88).
# The mana comes every two seconds, from five seconds after the last spell.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester35'; Character = 'Wellspring'; NeedsCommit = '83bb8353'
    Seconds = 170
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/cast [target=player] Flash Heal'; F3 = '/cast [target=player] Divine Spirit'; F7 = '/startattack'; F9 = "/target $enemy" }
    # The record calls the own power rage; of a priest it is mana.
    Watch = @{ log = $true; auras = $true; combat = $true; rage = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 1700; Observe = @{ name = 'spend'; cond = 'spent'; mana = 3000; seconds = 45; setup = 'the priest did not spend 3000 mana' } }
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'wait'; wait = 8; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'plain'; cond = 'wait'; wait = 12; seconds = 14 } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'spirit'; cond = 'buff'; who = 'player'; spell = 'Divine Spirit'; seconds = 15; setup = 'no Divine Spirit' } }
        @{ Keys = @(); Observe = @{ name = 'rest2'; cond = 'wait'; wait = 8; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'inspired'; cond = 'wait'; wait = 12; seconds = 14 } }
        @{ Keys = @('F9', 'F7', 'W:250'); Every = 1000; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Wellspring'; to = "to=$enemy"; seconds = 30; setup = 'no blow on the dummy' } }
        @{ Keys = @('F7'); Every = 3000; Observe = @{ name = 'fight'; cond = 'wait'; wait = 12; seconds = 14 } }
    )
    NotProven = 'Mana Regen on the character window', 'Recovery while spells are used (Mage Armor)'
    Problem = {
        $late = Last @(Lines 'log' 'SPELL_HEAL', 'by=Wellspring'); $plain = Step 'plain'
        if ($late -and $plain -and $late.At -gt $plain.From - 5) { 'a heal came less than five seconds before the first measurement' }
    }
    Judge = {
        # What came in, one amount for every time that the mana went up.
        $gains = { param($step)
            $all = @(Lines 'rage')
            $out = @(for ($i = 1; $i -lt $all.Count; $i++) {
                    $more = [int] $all[$i].F.now - [int] $all[$i - 1].F.now
                    if ($more -gt 0 -and $all[$i].At -gt $step.From -and $all[$i].At -le $step.To) { $more }
                })
            $out | Sort-Object
        }
        $middle = { param($list) if (@($list).Count -ge 4) { @($list)[[int] [math]::Floor(@($list).Count / 2)] } }
        $plain = Step 'plain'; $inspired = Step 'inspired'; $fight = Step 'fight'
        if (!$plain) { return }
        $first = @(& $gains $plain); $before = & $middle $first
        Check 'Mana comes back every two seconds' $(if ($before) { $first.Count -in 5, 6, 7 } else { $false }) "$($first.Count) times in 12 s: $($first -join ', ')"
        if (!$before -or !$inspired) { return }
        $second = @(& $gains $inspired); $after = & $middle $second
        Check 'With Divine Spirit more each time' $(if ($after) { $after -ge $before * 1.1 } else { $false }) "$before, then $after"
        if (!$after -or !$fight) { return }
        $third = @(& $gains $fight); $same = & $middle $third
        $off = @(Lines 'combat' 'on=0' | Where-Object { $_.At -gt $fight.From -and $_.At -lt $fight.To }).Count
        Check 'In a fight without spells just as much' $(if ($off) { $null } elseif ($same) { [math]::Abs($same - $after) -le 2 } else { $false }) $(if ($same) { "$after, then $same" } else { "$($third.Count) times in 12 s" })
    }
}
