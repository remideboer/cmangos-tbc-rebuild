# 6.136 A clam opens by itself and has its meat inside.
@{
    Account = 'tester11'; Character = 'Locksmith'; NeedsCommit = '260a714d'
    Place = @{ map = 0; x = -4861; y = 743.5; radius = 6; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = @{ F6 = '/use Big-mouth Clam'; F5 = '/script for i = 1, GetNumLootItems() do LootSlot(i) end' }
    # Big-mouth Clam, Zesty Clam Meat.
    Watch = @{ loot = $true; bag = @(7973, 7974) }
    Steps = @(
        @{ Keys = @('F6'); Every = 3000; Observe = @{ name = 'clam'; cond = 'loot'; seconds = 30 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'eat'; cond = 'closed'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'A click with the mouse: the test uses /use, which does the same'
    Problem = {
        $bag = First (Lines 'bag')
        if ($bag -and $bag.F.i7973 -lt 1) { 'the clam is not in the bags; a new start of the world brings it back' }
    }
    Judge = {
        $s = Step 'end'; $end = if ($s) { (Held 'bag' ($s.To + 0.1)).F }
        Check 'The clam has Zesty Clam Meat' $(if ($end) { $end.i7974 -ge 1 } elseif ($timeouts -contains 'clam') { $false }) "$($end.i7974)"
        Check 'The clam is gone' $(if ($end) { $end.i7973 -eq 0 }) "$($end.i7973) left"
    }
}
