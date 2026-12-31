# 6.530 Each of three orange dishes gives one point of Cooking, and the chat says so once, at once.
@{
    Account = 'tester38'; Character = 'Skillet'; NeedsCommit = 'a6e0f61d'
    Seconds = 110
    Patience = 30
    Watch = @{ cast = $true; skill = 'Cooking'; gains = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('1'); Every = 14000; Observe = @{ name = 'fire'; cond = 'cast'; spell = 'Basic Campfire'; seconds = 30; setup = 'no campfire' } }
        @{ Keys = @('2'); Every = 5000; Observe = @{ name = 'dish 1'; cond = 'cast'; spell = 'Charred Wolf Meat'; seconds = 15; setup = 'no dish' } }
        @{ Keys = @('2'); Every = 5000; Observe = @{ name = 'dish 2'; cond = 'cast'; spell = 'Charred Wolf Meat'; seconds = 15; setup = 'no second dish' } }
        @{ Keys = @('2'); Every = 5000; Observe = @{ name = 'dish 3'; cond = 'cast'; spell = 'Charred Wolf Meat'; seconds = 15; setup = 'no third dish' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The bar in the window of Cooking; the client has the number', 'The other professions'
    Problem = {
        # The recipe is orange until 45.
        $begin = First (Lines 'skill')
        if ((Step 'dish 1') -and (!$begin -or $begin.F.rank -gt 40)) { "Cooking is $($begin.F.rank) at the start: no orange recipe any more" }
    }
    Judge = {
        if (!(Step 'end')) { return }
        $begin = (First (Lines 'skill')).F.rank
        $dishes = @(Lines 'cast' 'succeeded;spell=Charred Wolf Meat')
        $said = @(Lines 'gain' 'Cooking' | ForEach-Object { if ($_.Text -match '(\d+)\.?$') { [int] $Matches[1] } })
        $want = @(1..$dishes.Count | ForEach-Object { $begin + $_ })
        Check 'The chat names each point once' (($said -join ',') -eq ($want -join ',')) "$($dishes.Count) dishes, in the chat: $($said -join ', ')"
        $slow = @(foreach ($dish in $dishes) { $next = First @(Lines 'gain' 'Cooking' | Where-Object At -ge ($dish.At - 0.3)); if ($next) { $next.At - $dish.At } else { 99 } })
        Check 'at once after the dish' (!@($slow | Where-Object { $_ -gt 1.5 }).Count) (($slow | ForEach-Object { if ($_ -eq 99) { 'never' } else { '{0:0.0} s' -f $_ } }) -join ', ')
        $now = (Last (Lines 'skill')).F.rank
        Check 'and the skill has gone up with it' ($now -eq $begin + $dishes.Count) "from $begin to $now"
    }
}
