# Puts Rejuvenation on the first button of Shifter, for 6.303. After O.7, in which Shifter was a companion with Mark of the Wild there.
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '30d9bca8'
    Seconds = 40
    Patience = 30
    # The highest rank is the last one in the book.
    Helpers = @{ F5 = '/script for i=1,400 do if GetSpellName(i,"spell")=="Rejuvenation" then PickupSpell(i,"spell") PlaceAction(1) ClearCursor() end end' }
    Watch = @{ auras = $true; cast = $true }
    Steps = @(
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'button'; cond = 'wait'; wait = 17; seconds = 21 } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'given'; cond = 'buff'; who = 'player'; spell = 'Rejuvenation'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'What the companion does with it: 6.303'
    Judge = { Check 'The first button gives Rejuvenation' (Step 'given').Met "$((Held 'buffs' $finished.At).F.names)" }
}
