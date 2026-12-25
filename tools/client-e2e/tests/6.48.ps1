# 6.48 The attack power of the character window, and the damage with and without the hammer.
@{
    Account = 'tester6'; Character = 'Bulwark'; NeedsCommit = '676370af'
    Seconds = 70
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/script PickupInventoryItem(16) PutItemInBackpack()'; F3 = '/equip Battleworn Hammer' }
    Watch = @{ sheet = $true; hand = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'armed'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'bare'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'again'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Dragging the hammer with the mouse'
    Problem = {
        $bare = Step 'bare'
        if ($bare -and (Held 'hand' $bare.To).F.item -ne 'none') { 'the hammer stayed in the hand' }
    }
    Judge = {
        $armed = (Held 'sheet' (Step 'armed').To).F; $bare = (Held 'sheet' (Step 'bare').To).F; $again = (Held 'sheet' (Step 'again').To).F
        Check 'Attack power is far above 0' $(if ($armed) { $armed.attack -gt 200 }) "$($armed.attack)"
        Check 'Less damage without the hammer' $(if ($armed -and $bare) { $bare.high -lt $armed.low }) "$($armed.low)-$($armed.high) to $($bare.low)-$($bare.high)"
        Check 'The same damage with it again' $(if ($armed -and $again) { $again.low -eq $armed.low -and $again.high -eq $armed.high }) "$($again.low)-$($again.high)"
    }
}
