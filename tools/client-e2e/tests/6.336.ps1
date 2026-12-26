# 6.336 Basic Campfire asks for no wood and no flint, at a quiet place.
@{
    Account = 'tester16'; Character = 'Caller'; NeedsCommit = 'abdf8254'
    Seconds = 90
    Patience = 5
    Watch = @{ log = $true; cast = $true; bag = @(4470, 4471); own = $true }
    Helpers = @{ F6 = '/cast Basic Campfire' }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'fire'; cond = 'cast'; spell = 'Basic Campfire'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The look of the fire; see the picture of "end"'
    Judge = {
        $fire = Step 'fire'
        if (!$fire) { return }
        $bag = Held 'bag' $fire.From
        $asked = First @(Lines 'error' | Where-Object { $_.Text -match 'reagent' })
        $empty = $bag -and $bag.F.i4470 -eq 0 -and $bag.F.i4471 -eq 0
        Check 'The cast is done without wood' $(if ($empty) { if ($asked) { $false } elseif ($fire.Met) { $true } }) $(if ($asked) { $asked.Text } elseif ($fire.Met) { 'yes' } else { "$((Last (Lines 'error')).Text)" })
    }
}
