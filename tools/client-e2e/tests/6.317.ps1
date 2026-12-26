# 6.317 Swiftmend can only be used with Rejuvenation or Regrowth, heals for all of it at once and takes it away.
# 6.318 Ferocious Bite uses all the energy that is left.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = 'c753a0bd'
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F3 = '/cast Cat Form'; F4 = '/cast [target=player] Rejuvenation'; F5 = '/cancelform'; F6 = '/cast [target=player] Swiftmend'; F8 = '/target Shifter'; F9 = '/targetenemy'
        F7 = '/script PickupInventoryItem(5) PutItemInBackpack()'; F10 = '/script PickupInventoryItem(7) PutItemInBackpack()'; F11 = '/script PickupInventoryItem(8) PutItemInBackpack()'
        F12 = "/equip Heavy Clefthoof Vest`n/equip Heavy Clefthoof Leggings`n/equip Heavy Clefthoof Boots"; F2 = '/cast Mangle (Cat)()'; F1 = '/cast Ferocious Bite' }
    Watch = @{ log = $true; auras = $true; usable = 'Swiftmend'; rage = $true; combo = $true; powerType = $true; cast = $true }
    Steps = @(
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'no form'; cond = 'power'; kind = 0; seconds = 30; setup = 'the druid stays in a form' } }
        # Gear that is put on again brings no health with it, so there is something to heal.
        @{ Keys = @('F7', 'F10', 'F11'); Every = 1200; Observe = @{ name = 'bare'; cond = 'wait'; wait = 17; seconds = 20 } }
        @{ Keys = @('F12'); Every = 2500; Observe = @{ name = 'wounded'; cond = 'missing'; health = 800; seconds = 15; setup = 'the druid has all its health' } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'self'; cond = 'unit'; who = 'target'; unit = 'Shifter'; seconds = 10; setup = 'could not select the druid' } }
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 1.5; seconds = 3 } }
        @{ Keys = @('F4'); Every = 4000; Observe = @{ name = 'rejuvenation'; cond = 'buff'; who = 'player'; spell = 'Rejuvenation'; seconds = 12; setup = 'no Rejuvenation' } }
        @{ Keys = @(); Observe = @{ name = 'with it'; cond = 'wait'; wait = 1.7; seconds = 3 } }
        @{ Keys = @('F6'); Every = 1700; Observe = @{ name = 'swiftmend'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'spell=Swiftmend'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'cat'; cond = 'power'; kind = 3; seconds = 12; setup = 'no Cat Form' } }
        @{ Keys = @('F2'); Every = 1300; Observe = @{ name = 'points'; cond = 'combo'; count = 5; seconds = 50; setup = 'no five combo points with Mangle' } }
        @{ Keys = @(); Observe = @{ name = 'energy'; cond = 'rested'; mana = 90; seconds = 15; setup = 'the energy does not come back' } }
        @{ Keys = @('F1'); Every = 1300; Observe = @{ name = 'bite'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Ferocious Bite'; by = 'by=Shifter'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The icon of Swiftmend itself: the druid has no button of it, so the record asks the client whether it can be used', 'Regrowth', 'How much the extra energy adds to the bite'
    Judge = {
        $before = Step 'before'; $with = Step 'with it'; $after = Step 'after'
        if ($before) {
            $free = "$((Held 'buffs' $before.To).F.names)" -notmatch 'Rejuvenation|Regrowth'
            Check '6.317 Swiftmend cannot be used without Rejuvenation' $(if ($free) { (Held 'usable' $before.To).F.on -eq 0 }) (Held 'usable' $before.To).Text
        }
        if ($with) { Check '6.317 It can with Rejuvenation' ((Held 'usable' $with.To).F.on -eq 1) (Held 'usable' $with.To).Text }
        $heal = First (Lines 'log' 'SPELL_HEAL;spell=Swiftmend')
        # Four ticks of 265, and more for the healing of the gear.
        Check '6.317 It heals more than a thousand at once' $(if ($heal) { $heal.F.amount -gt 1000 } elseif ($timeouts -contains 'swiftmend') { $false }) "$($heal.F.amount)"
        if ($heal -and $after) { Check '6.317 and Rejuvenation is gone' ("$((Held 'buffs' $after.To).F.names)" -notmatch 'Rejuvenation') "$((Held 'buffs' $after.To).F.names)" }
        if (!(Step 'bite')) { return }
        $bite = First (Lines 'log' 'SPELL_DAMAGE;spell=Ferocious Bite', 'by=Shifter')
        Check '6.318 Ferocious Bite lands' $(if ($bite) { $true } elseif (!@(Lines 'log' 'SPELL_MISSED;spell=Ferocious Bite').Count) { $false }) "$($bite.F.amount)"
        if ($bite -and (Step 'end')) {
            $had = (Held 'rage' ($bite.At - 0.4)).F.now
            $left = (@(Lines 'rage' | Where-Object { $_.At -ge $bite.At - 0.3 -and $_.At -le $bite.At + 0.7 } | ForEach-Object { $_.F.now }) + $had | Measure-Object -Minimum).Minimum
            # It costs 35. A tick of 20 can come in the same moment.
            Check '6.318 It leaves no energy' $(if ($had -ge 80) { $left -le 20 }) "$had to $left"
        }
    }
}
