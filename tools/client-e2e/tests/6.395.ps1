# 6.395 The Darkmoon Faire next to Goldshire comes with its holiday and goes with it.
@{
    Account = 'tester20'; Character = 'Fairgoer'; NeedsCommit = '3cd9f971'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .holiday stop 84'; F3 = '/say .holiday start 84'; F4 = '/target Gelvas Grimegate'; F5 = '/cleartarget' }
    Watch = @{ chat = $true }
    Steps = @(
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'before'; cond = 'wait'; wait = 17; seconds = 19 } }
        @{ Keys = @(); Observe = @{ name = 'nobody'; cond = 'gone'; seconds = 2; setup = 'the fair was already there' } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'on'; cond = 'chat'; text = 'runs until the server starts again'; seconds = 15 } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'there'; cond = 'target'; unit = 'Gelvas Grimegate'; full = 0; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'off'; cond = 'chat'; text = 'is over until the server starts again'; seconds = 15 } }
        @{ Keys = @('F5', 'F4'); Every = 1500; Observe = @{ name = 'after'; cond = 'wait'; wait = 7; seconds = 9 } }
        @{ Keys = @(); Observe = @{ name = 'empty'; cond = 'gone'; seconds = 2 } }
    )
    NotProven = 'The tents; see the pictures', 'Handing in five tickets, which needs a click on Gelvas'
    Problem = { if (@(Lines 'chat' 'do not have access').Count) { 'this account may not use .holiday' } }
    Judge = {
        $there = Step 'there'; $empty = Step 'empty'
        if (!$there) { return }
        Check 'Gelvas Grimegate comes with the fair' $there.Met $(if ($there.Met) { 'can be selected' } else { 'cannot be selected' })
        if ($empty) { Check 'and goes with it' $empty.Met $(if ($empty.Met) { 'cannot be selected' } else { 'can still be selected' }) }
    }
}
