# 6.361 With free equipment a mage cannot cast with a shield, hears why, and can again without it.
@{
    Account = 'tester17'; Character = 'Shieldmage'; NeedsCommit = 'b028676b'; Setting = 'FreeEquipment.Enable'
    Seconds = 80
    Patience = 30
    Helpers = @{ F4 = '/equip Worn Wooden Shield'; F6 = '/run PickupInventoryItem(17) PutItemInBackpack()' }
    Watch = @{ off = $true; cast = $true; known = @('War Caster') }
    Steps = @(
        # A second run begins with the shield on.
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'bare'; cond = 'wait'; wait = 16; seconds = 20 } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'shield'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'refused'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'off'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'cast'; cond = 'cast'; spell = 'Frost Armor'; seconds = 12 } }
    )
    NotProven = 'Learning War Caster at Jennea Cannon: that asks for a click', 'Another spell than Frost Armor'
    Problem = {
        $shield = Step 'shield'; $off = Step 'off'; $cast = Step 'cast'
        if ($shield -and (Held 'off' $shield.To).F.item -ne 2362) { 'the shield is not worn (6.358)' }
        elseif ((Last (Lines 'known')).F.names) { 'the mage knows War Caster already: only a new start of the world takes it away' }
        elseif ($off -and (Held 'off' $off.To).F.item -ne 'none') { 'the shield did not come off' }
        elseif ($cast -and !$cast.Met) { "Frost Armor does not work without the shield either: $(@(Lines 'error' | Where-Object At -ge $cast.From | ForEach-Object Text) -join ', ')" }
    }
    Judge = {
        $refused = Step 'refused'
        if (!$refused) { return }
        $in = { $_.At -ge $refused.From -and $_.At -le $refused.To }
        $done = @(Lines 'cast' 'succeeded;spell=Frost Armor' | Where-Object $in)
        $said = @(Lines 'error' | Where-Object $in | ForEach-Object Text | Select-Object -Unique)
        $told = $said -contains 'You cannot cast with a shield before you learn War Caster.'
        Check 'Frost Armor fails with the shield' $(if ($done.Count) { $false } elseif ($said.Count) { $true }) $(if ($done.Count) { 'it was cast' } else { $said -join ', ' })
        Check 'and the game says why' $(if ($told) { $true } elseif ($said.Count -or $done.Count) { $false }) ($said -join ', ')
        $cast = Step 'cast'
        if ($cast) { Check 'Without the shield it works' $(if ($cast.Met) { $true }) "$($cast.Met)" }
    }
}
