# 6.212 Equipping looks at the level and the class; a sword for two hands sends the shield to the bag; two swords fit.
@{
    Account = 'tester15'; Character = 'Outfitter'; NeedsCommit = '35d96bd4'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = "/equip Jouster's Chestplate"; F3 = '/equip Torchlight Wand'; F4 = '/equip Bastard Sword'; F5 = '/equip Enamelled Broadsword'; F6 = '/equipslot 17 Shortsword' }
    Watch = @{ hand = $true; off = $true; bag = @(8157, 5240, 1194, 2129) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'plate'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'wand'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'two hands'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F5', 'F6'); Every = 1800; Observe = @{ name = 'two swords'; cond = 'wait'; wait = 7; seconds = 9 } }
    )
    NotProven = 'A click with the right mouse button; the macros ask the server the same', 'Skill and profession'
    Problem = {
        $start = Step 'before'
        if ($start -and ((Held 'off' $start.To).F.item -ne 2129 -or (Held 'hand' $start.To).F.item -ne 4765)) { 'it does not begin with the broadsword and the shield: only a new start of the world puts them back' }
        elseif ($start -and (Held 'bag' $start.To).F.i1194 -ne 1) { 'the Bastard Sword is not in the bag' }
    }
    Judge = {
        foreach ($try in @('plate', 'i8157', 'level 40', 'Plate of level 40 is refused'), @('wand', 'i5240', 'that item', 'A wand is refused')) {
            $step = Step $try[0]
            if (!$step) { continue }
            $said = @(Lines 'error' | Where-Object { $_.At -ge $step.From -and $_.At -le $step.To + 0.3 } | ForEach-Object Text)
            Check $try[3] ([bool] @($said | Where-Object { $_ -match $try[2] }).Count) ($said -join ', ')
            Check "and stays in the bag: $($try[0])" ((Held 'bag' $step.To).F[$try[1]] -eq 1) "$((Held 'bag' $step.To).F[$try[1]])"
        }
        $two = Step 'two hands'
        if ($two) {
            Check 'The sword for two hands is worn' ((Held 'hand' $two.To).F.item -eq 1194) "$((Held 'hand' $two.To).F.item)"
            Check 'and the shield is in the bag' ((Held 'off' $two.To).F.item -eq 'none' -and (Held 'bag' $two.To).F.i2129 -eq 1) "other hand $((Held 'off' $two.To).F.item)"
        }
        $both = Step 'two swords'
        if ($both) { Check 'A sword in each hand' ((Held 'hand' $both.To).F.item -eq 4765 -and (Held 'off' $both.To).F.item -eq 2131) "$((Held 'hand' $both.To).F.item) and $((Held 'off' $both.To).F.item)" }
    }
}
