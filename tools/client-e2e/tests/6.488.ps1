# 6.488 Frenzied Regeneration turns up to 10 rage a second into health (D-89). A dummy does not hurt the druid, so the wound comes from
# armor with stamina that goes off and on again: the health that it gives is empty then.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '78705646'
    Seconds = 230
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{
        F2 = '/run PickupInventoryItem(5) PutItemInBackpack()'; F3 = '/run PickupInventoryItem(7) PutItemInBackpack()'; F4 = '/run PickupInventoryItem(8) PutItemInBackpack()'
        F5 = '/cancelform'; F6 = "/equip Heavy Clefthoof Vest`n/equip Heavy Clefthoof Leggings`n/equip Heavy Clefthoof Boots"
        F7 = '/cast Frenzied Regeneration'; F8 = '/startattack'; F9 = "/target $enemy"
    }
    Watch = @{ log = $true; auras = $true; combat = $true; own = $true; rage = $true; powerType = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'no form'; cond = 'power'; kind = 0; seconds = 30; setup = 'the druid stays in a form' } }
        @{ Keys = @('F2', 'F3', 'F4'); Every = 1500; Observe = @{ name = 'off'; cond = 'wait'; wait = 26; seconds = 28 } } # the druid is in no form at the login, so this begins during the loading screen
        @{ Keys = @('F6'); Every = 2500; Observe = @{ name = 'wound'; cond = 'missing'; health = 800; seconds = 15; setup = 'the armor made no wound of 800 health' } }
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'bear'; cond = 'power'; kind = 1; seconds = 15; setup = 'no Dire Bear Form' } }
        @{ Keys = @('F9', 'F8', 'W:200'); Every = 1000; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Shifter'; to = "to=$enemy"; seconds = 30; setup = 'no blow on the dummy' } }
        @{ Keys = @('F8'); Every = 3000; Observe = @{ name = 'fifty'; cond = 'rested'; mana = 50; seconds = 90; setup = 'no 50 rage' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'frenzy'; cond = 'buff'; who = 'player'; spell = 'Frenzied Regeneration'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'ten'; cond = 'wait'; wait = 11; seconds = 13 } }
    )
    NotProven = 'The green numbers above the druid; see the pictures', 'The other ranks', 'The same of a companion that is a bear'
    Judge = {
        $fifty = Step 'fifty'; $frenzy = Step 'frenzy'; $ten = Step 'ten'
        if (!$fifty -or !$frenzy) { return }
        $health = { param($at) [int] (Held 'own' $at).F.health }
        $from = & $health $fifty.From; $to = & $health $fifty.To
        Check 'In the fight health does not come by itself' ($to -le $from) "$from, then $to"
        Check 'Frenzied Regeneration can be used' $frenzy.Met $(if ($frenzy.Met) { 'on the druid' } else { "$((Last (Lines 'error')).Text)" })
        if (!$frenzy.Met -or !$ten) { return }
        $heals = @(Lines 'log' 'SPELL_HEAL;spell=Frenzied Regeneration', 'to=Shifter' | Where-Object At -gt $frenzy.From)
        $gaps = @(for ($i = 1; $i -lt $heals.Count; $i++) { $heals[$i].At - $heals[$i - 1].At })
        Check 'It heals every second' $(if ($heals.Count -ge 4) { !@($gaps | Where-Object { $_ -lt 0.6 -or $_ -gt 1.5 }).Count } else { $false }) "$($heals.Count) heals: $(($heals | ForEach-Object { $_.F.amount }) -join ', ')"
        $end = & $health $ten.To
        Check 'The health of the druid rises' ($end -gt $to) "$to, then $end"
        # Blows bring rage meanwhile, so only what goes away at once is counted.
        $rage = @(Lines 'rage')
        $drops = @(for ($i = 1; $i -lt $rage.Count; $i++) {
                $less = [int] $rage[$i - 1].F.now - [int] $rage[$i].F.now
                if ($less -gt 0 -and $rage[$i].At -gt $frenzy.From -and $rage[$i].At -le $ten.To) { $less }
            })
        Check 'Every time at most 10 rage goes' $(if ($drops.Count) { !@($drops | Where-Object { $_ -gt 10 }).Count } else { $false }) ($drops -join ', ')
    }
}
