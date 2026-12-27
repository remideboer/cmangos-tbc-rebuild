# 6.358 With free equipment a mage of level 1 wears a sword for two hands of level 16, and a sword and a shield; the skills begin at 1 of 5.
@{
    Account = 'tester17'; Character = 'Novice'; NeedsCommit = 'b028676b'; Setting = 'FreeEquipment.Enable'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/equip Espadon'; F3 = '/equip Shortsword'; F4 = '/equip Worn Wooden Shield' }
    Watch = @{ hand = $true; off = $true; bag = @(2024, 2131, 2362); red = @(2024, 2131, 2362); skill = @('Swords', 'Two-Handed Swords') }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'two hands'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'sword'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'shield'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'A click with the right mouse button; the macros ask the server the same', 'The skill window itself; the numbers come from the same list'
    Problem = {
        $start = Step 'before'
        if ($start) {
            $bag = Held 'bag' $start.To
            if ((Held 'hand' $start.To).F.item -ne 'none' -or (Held 'off' $start.To).F.item -ne 'none') { 'the hands are not empty: only a new start of the world puts the items back in the bag' }
            elseif (!$bag.F.i2024 -or !$bag.F.i2131 -or !$bag.F.i2362) { "not everything is in the bag: $($bag.Text)" }
        }
    }
    Judge = {
        $start = Step 'before'
        # Red for the level of the Espadon is right: the client knows no better. Red for the kind of item is not.
        foreach ($item in @(2024, 'Espadon'), @(2131, 'Shortsword'), @(2362, 'Worn Wooden Shield')) {
            $red = if ($start) { Held "red$($item[0])" $start.To }
            $kind = @("$($red.F.text)" -split '/' | Where-Object { $_ -in 'Sword', 'Shield', 'Two-Hand', 'One-Hand', 'Main Hand', 'Off Hand' })
            Check "The kind of the $($item[1]) is not red" $(if ($red) { !$kind.Count }) $(if ($red) { "red: $($red.F.text)" } else { 'no lines read' })
        }
        foreach ($try in @('two hands', 'hand', 2024, 'Espadon'), @('sword', 'hand', 2131, 'Shortsword'), @('shield', 'off', 2362, 'Worn Wooden Shield')) {
            $step = Step $try[0]
            if (!$step) { continue }
            $worn = (Held $try[1] $step.To).F.item -eq $try[2]
            $said = @(Lines 'error' | Where-Object { $_.At -ge $step.From -and $_.At -le $step.To + 0.3 } | ForEach-Object Text)
            # Nothing worn and nothing said: the key may not have arrived.
            Check "The $($try[3]) is worn" $(if ($worn) { $true } elseif ($said.Count) { $false }) $(if ($said.Count) { $said -join ', ' } else { "$((Held $try[1] $step.To).F.item)" })
            $skill = @{ 'two hands' = 'skill2'; sword = 'skill1' }[$try[0]]
            if (!$skill -or !$worn) { continue }
            $now = Held $skill $step.To
            Check "and its skill is 1 of 5: $($try[3])" ($now -and $now.F.rank -eq 1 -and $now.F.max -eq 5) $(if ($now) { $now.Text } else { 'the skill is not in the window' })
        }
        $end = Step 'shield'
        if ($end) { Check 'The sword stays in the hand beside the shield' $(if ((Held 'off' $end.To).F.item -eq 2362) { (Held 'hand' $end.To).F.item -eq 2131 }) "$((Held 'hand' $end.To).F.item)" }
    }
}
