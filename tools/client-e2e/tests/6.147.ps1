# 6.147 A fishing pole and a lure raise the skill; without a pole Fishing refuses.
@{
    Account = 'tester12'; Character = 'Angler'; NeedsCommit = '676370af'
    Seconds = 70
    Patience = 30
    Casts = $false # the client itself refuses Fishing, and a lure is an item
    Helpers = @{ F2 = "/use Shiny Bauble`n/use 16"; F3 = '/script PickupInventoryItem(16) PutItemInBackpack()' }
    Watch = @{ skill = 'Fishing'; hand = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'pole'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'lure'; cond = 'wait'; wait = 8; seconds = 10 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'bare'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('1'); Every = 2000; Observe = @{ name = 'refused'; cond = 'refused'; text = ''; later = 0.1; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'Better fish (6.144)', 'That the lure wears off after ten minutes'
    Problem = {
        $bare = Step 'bare'
        if ($bare -and (Held 'hand' $bare.To).F.item -ne 'none') { 'the pole stayed in the hand' }
    }
    Judge = {
        $pole = (Held 'skill' (Step 'pole').To).F; $lure = (Held 'skill' (Step 'lure').To).F
        Check 'The pole gives 20' $(if ($pole) { $pole.bonus -eq 20 }) "$($pole.rank) + $($pole.bonus)"
        Check 'With the lure 45' $(if ($lure) { $lure.bonus -eq 45 }) "$($lure.rank) + $($lure.bonus)"
        $try = Step 'refused'
        $cast = First @(Lines 'cast' 'Fishing' | Where-Object { $try -and $_.At -ge $try.From -and $_.Text -match '^(start|succeeded)' })
        $no = Last @(Lines 'error' | Where-Object { $try -and $_.At -ge $try.From })
        Check 'No fishing without a pole' $(if ($cast) { $false } elseif ($no) { $true }) "$($no.Text)"
    }
}
