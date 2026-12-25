# 6.124 The health of a talent is there at once after a new login. Right after 6.123.
@{
    Account = 'tester11'; Character = 'Embraced'; NeedsCommit = '676370af'
    Seconds = 40
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ sheet = $true; own = $true; previous = $true }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'A logout with wounds'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Embraced') { 'the last login was another character: run 6.123 first' }
    }
    Judge = {
        $own = First (Lines 'own'); $sheet = First (Lines 'sheet')
        Check 'The first moment has 4180 health' $(if ($own) { $own.F.health -eq 4180 }) "$($own.F.health)"
        Check 'of 4180' $(if ($sheet) { $sheet.F.health -eq 4180 }) "$($sheet.F.health)"
    }
}
