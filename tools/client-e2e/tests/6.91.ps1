# 6.91 The spell damage of two rings in the character window, and Fire Blast with it. The dummy stays in the fight and rings do not
# change in a fight, so the ring is off and on again before the spell.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester8'; Character = 'Spellpower'; NeedsCommit = '676370af'
    Seconds = 100
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/script PickupInventoryItem(11) PutItemInBackpack()'; F3 = '/equip QATest +1000 Spell Dmg Ring'; F9 = '/targetenemy' }
    Watch = @{ sheet = $true; log = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'both'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'one'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'both again'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'blast'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Fire Blast'; by = 'by=Spellpower'; seconds = 25; setup = 'Fire Blast did not hit' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'Fire Blast with the small ring only (680 to 800)'
    Judge = {
        foreach ($look in @('both', 1033), @('one', 33), @('both again', 1033)) {
            $sheet = (Held 'sheet' (Step $look[0]).To).F
            Check "Bonus damage $($look[1]): $($look[0])" $(if ($sheet) { $sheet.fire -eq $look[1] }) "$($sheet.fire)"
        }
        $hit = First (Lines 'log' 'SPELL_DAMAGE', 'spell=Fire Blast', 'by=Spellpower')
        # A critical spell does half as much again.
        $worth = if ($hit) { [math]::Round($hit.F.amount / $(if ($hit.F.crit -eq 1) { 1.5 } else { 1 })) }
        Check 'Fire Blast does 1100 to 1230' $(if ($hit) { $worth -ge 1095 -and $worth -le 1235 }) "$worth"
    }
}
