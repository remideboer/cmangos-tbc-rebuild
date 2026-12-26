# 6.324 The reputation is the same after a new login. Right after 6.323, whose record says the numbers.
@{
    Account = 'tester13'; Character = 'Privateer'; NeedsCommit = 'a75208f7'
    Seconds = 45
    Patience = 40
    Casts = $false
    Helpers = @{ F5 = '/script ExpandFactionHeader(0)' }
    Watch = @{ factions = @('Booty Bay', 'Ratchet', 'Gadgetzan', 'Everlook', 'Bloodsail Buccaneers'); previous = $true }
    Steps = @(
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'look'; cond = 'wait'; wait = 18; seconds = 22 } }
    )
    NotProven = 'The reputation after a restart of the server'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Privateer' -or "$($before.F.factions)" -notmatch 'Booty Bay') { 'the last login has no reputation: run 6.323 first' }
    }
    Judge = {
        $was = "$((First (Lines 'previous')).F.factions)"; $is = "$((Held 'factions' (Step 'look').To).F.names)"
        Check 'The reputation is the same' ($is -eq $was) "$was, then $is"
    }
}
