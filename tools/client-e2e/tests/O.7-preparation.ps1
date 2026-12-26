# Puts Mark of the Wild on the first button of Shifter: a companion only uses the first four spells of its bar. For O.7.
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '30d9bca8'
    Seconds = 40
    Patience = 30
    # The highest rank is the last one in the book.
    Helpers = @{ F5 = '/script for i=1,400 do if GetSpellName(i,"spell")=="Mark of the Wild" then PickupSpell(i,"spell") PlaceAction(1) ClearCursor() end end' }
    Watch = @{ auras = $true; cast = $true }
    Steps = @(
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'button'; cond = 'wait'; wait = 17; seconds = 21 } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'given'; cond = 'buff'; who = 'player'; spell = 'Mark of the Wild'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'What the companion does with it: O.7'
    Judge = { Check 'The first button gives Mark of the Wild' (Step 'given').Met "$((Held 'buffs' $finished.At).F.names)" }
}
