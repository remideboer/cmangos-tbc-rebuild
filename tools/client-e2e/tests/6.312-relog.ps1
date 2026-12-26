# 6.312 The imp has the same name after a new login. Right after 6.312, whose record says the name.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '09029298'
    Seconds = 40
    Patience = 40
    Casts = $false
    Helpers = @{}
    Watch = @{ petbar = $true; pet = $true; previous = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } }
    )
    NotProven = 'The name after a restart of the server'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Demonist' -or "$($before.F.pet)" -in '', 'nil') { 'the last login had no demon: run 6.312 first' }
        elseif ($before.F.pet -eq 'Unknown') { 'the add-on did not keep the name of the last login' }
    }
    Judge = {
        $was = (First (Lines 'previous')).F.pet; $is = "$((Held 'pet' (Step 'look').To).F.name)"
        Check 'The demon has the same name' $(if ($is -and $is -ne 'none') { $is -eq $was -and $is -ne 'Unknown' }) "$was, then $is"
    }
}
