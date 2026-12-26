# 6.151 The talents are there after a new login, and the free points are 61 less what is spent. Right after 6.151-preparation.
@{
    Account = 'tester12'; Character = 'Respec'; NeedsCommit = '0a294c79'
    Seconds = 40
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ talents = $true; previous = $true }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'Points in more than one tree'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Respec') { 'the last login was another character: run 6.151-preparation first' }
        elseif ($before.F.talents -notmatch '\d') { 'no talent was learned before the logout' }
    }
    Judge = {
        $before = First (Lines 'previous'); $is = Held 'talents' (Step 'look').To
        Check 'The same talents' $(if ($is) { $is.F.names -eq $before.F.talents }) "$($before.F.talents) to $($is.F.names)"
        Check 'Free points are 61 less what is spent' $(if ($is) { [int] $is.F.free + [int] $is.F.spent -eq 61 }) "$($is.F.free) free, $($is.F.spent) spent"
    }
}
