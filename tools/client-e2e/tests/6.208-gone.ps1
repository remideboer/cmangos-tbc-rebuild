# 6.208 A pet that was dismissed is not there after a new login. Right after 6.208.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '2d89c2a4'
    Seconds = 40
    Patience = 40
    Casts = $false
    Helpers = @{}
    Watch = @{ petbar = $true; pet = $true; previous = $true }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'A pet of a hunter'
    Problem = { $before = First (Lines 'previous'); if (!$before -or $before.F.character -ne 'Demonist') { 'the last login was another character: run 6.208 first' } }
    Judge = { Check 'No pet' $(if (@(Lines 'petbar').Count) { !@(Lines 'petbar' | Where-Object { "$($_.F.names)" }).Count }) "$((Last (Lines 'petbar')).F.names)" }
}
