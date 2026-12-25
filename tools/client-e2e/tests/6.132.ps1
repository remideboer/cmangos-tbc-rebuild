# 6.132 A helm "of the Champion" has the three bonuses of its name, and the character window counts them.
@{
    Account = 'tester11'; Character = 'Prospector'; NeedsCommit = '676370af'
    Seconds = 50
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/script PickupInventoryItem(1) PutItemInBackpack()' }
    Watch = @{ sheet = $true; tips = @(1) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'worn'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'off'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Other suffixes'
    Judge = {
        $tip = (Held 'tip1' (Step 'worn').To).Text
        foreach ($bonus in '+24 Strength', '+37 Stamina', '+24 Defense Rating') {
            Check "The tooltip says $bonus" $(if ($tip) { $tip.Contains($bonus) }) "$tip"
        }
        $a = (Held 'sheet' (Step 'worn').To).F; $b = (Held 'sheet' (Step 'off').To).F
        Check 'Without it 24 strength less' $(if ($a -and $b) { $a.strength - $b.strength -eq 24 }) "$($a.strength) to $($b.strength)"
        Check 'and 37 stamina' $(if ($a -and $b) { $a.stamina - $b.stamina -eq 37 }) "$($a.stamina) to $($b.stamina)"
    }
}
