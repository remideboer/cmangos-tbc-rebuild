# 6.248 Conjure Water and Conjure Food put water and bread in the bag.
@{
    Account = 'tester15'; Character = 'Igniter'; NeedsCommit = '0cd5583a'
    Seconds = 90
    Patience = 40
    Helpers = @{}
    Watch = @{ bag = @(8077, 1487); cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        # A cast takes three seconds.
        @{ Keys = @('4'); Every = 5000; Observe = @{ name = 'water'; cond = 'cast'; spell = 'Conjure Water'; seconds = 15; setup = 'Conjure Water was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'pause'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('5'); Every = 5000; Observe = @{ name = 'food'; cond = 'cast'; spell = 'Conjure Food'; seconds = 15; setup = 'Conjure Food was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The line in the chat', 'Drinking and eating'
    Judge = {
        $end = Step 'end'
        if (!$end) { return }
        $first = First (Lines 'bag'); $last = Held 'bag' $end.To
        Check 'Conjure Water gives Conjured Mineral Water' ($last.F.i8077 -gt $first.F.i8077) "$($first.F.i8077) to $($last.F.i8077)"
        Check 'Conjure Food gives Conjured Pumpernickel' ($last.F.i1487 -gt $first.F.i1487) "$($first.F.i1487) to $($last.F.i1487)"
    }
}
