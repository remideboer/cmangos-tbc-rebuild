# 6.217 The voidwalker has the health of the gear of its warlock, at once, and loses it again.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '2d89c2a4'
    Seconds = 145
    Patience = 40
    Casts = $false
    # The four pieces are in the bag. An empty slot gives nothing to put away.
    Helpers = @{ F2 = '/equip Necromancer Leggings'; F3 = '/equip First Mate Hat'; F4 = "/equip Death's Head Vestment"; F5 = '/equip Silky Spider Cape'
        F6 = '/script PickupInventoryItem(1) PutItemInBackpack()'; F7 = '/script PickupInventoryItem(5) PutItemInBackpack()'
        F8 = '/script PickupInventoryItem(7) PutItemInBackpack()'; F9 = '/script PickupInventoryItem(15) PutItemInBackpack()' }
    Watch = @{ pet = $true; petbar = $true; sheet = $true; bag = @(2277, 2955, 10581, 10776) }
    Steps = @(
        # The voidwalker may be out already, and the keys come only when the world is loaded.
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('2'); Every = 13000; Observe = @{ name = 'voidwalker'; cond = 'petspell'; spell = 'Torment'; seconds = 45; setup = 'no voidwalker' } }
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F2', 'F3', 'F4', 'F5'); Every = 1200; Observe = @{ name = 'on'; cond = 'wait'; wait = 10; seconds = 12 } }
        @{ Keys = @('F6', 'F7', 'F8', 'F9'); Every = 1200; Observe = @{ name = 'off'; cond = 'wait'; wait = 10; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'Armor, attack and resistance of the voidwalker'
    Problem = {
        $before = Step 'before'; $on = Step 'on'; $end = Step 'end'
        if ($end) {
            $own = @($before, $on, $end | ForEach-Object { (Held 'sheet' $_.To).F.health })
            if ($own[1] -le $own[0]) { 'the warlock did not put the gear on' }
            elseif ($own[2] -ge $own[1]) { 'the warlock did not take the gear off' }
        }
    }
    Judge = {
        $most = @('before', 'on', 'end' | ForEach-Object { $step = Step $_; if ($step) { (Held 'pet' $step.To).F.max } })
        # It has 0.3 of the stamina of the warlock: 1 health for each of the first 20, 10 for each more (Pet::UpdateMaxHealth).
        $own = @('before', 'on' | ForEach-Object { $step = Step $_; if ($step) { $s = [math]::Floor((Held 'sheet' $step.To).F.stamina * 0.3); [math]::Min($s, 20) + 10 * [math]::Max($s - 20, 0) } })
        $told = $most -join ', '
        Check 'The gear gives the voidwalker the health of the gear' $(if ($most.Count -ge 2 -and $most[0] -and $own[1] -gt $own[0]) { $most[1] - $most[0] -eq $own[1] - $own[0] }) "$told; expected $($own[1] - $own[0]) more"
        Check 'and it goes with the gear' $(if ($most.Count -eq 3 -and $most[0]) { $most[2] -eq $most[0] }) $told
    }
}
