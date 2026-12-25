# 6.97 Defense, dodge, parry and block in the character window; defense and dodge fall without the greaves.
@{
    Account = 'tester9'; Character = 'Defender'; NeedsCommit = '676370af'
    Seconds = 50
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/script PickupInventoryItem(7) PutItemInBackpack()' }
    Watch = @{ sheet = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'dressed'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'less'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'That a boss hits less'
    Judge = {
        $a = (Held 'sheet' (Step 'dressed').To).F; $b = (Held 'sheet' (Step 'less').To).F
        Check 'Defense is 350 + 60' $(if ($a) { $a.defense -eq 410 }) "$($a.defense)"
        foreach ($chance in @('dodge', 7.9), @('parry', 7.4), @('block', 18.3)) {
            Check "$($chance[0]) is $($chance[1])%" $(if ($a) { [math]::Abs($a[$chance[0]] / 100.0 - $chance[1]) -le 0.1 }) "$($a[$chance[0]] / 100.0)%"
        }
        Check 'Without the greaves less defense' $(if ($a -and $b) { $b.defense -lt $a.defense }) "$($b.defense)"
        Check 'and less dodge' $(if ($a -and $b) { $b.dodge -lt $a.dodge }) "$($b.dodge / 100.0)%"
    }
}
