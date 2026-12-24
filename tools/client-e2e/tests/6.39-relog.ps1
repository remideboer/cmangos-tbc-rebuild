# 6.39 After a new login the warrior is still in the stance of the logout. Only right after 6.39: the record of that run,
# which the client loads at the login, says in which stance the character left.
@{
    Account = 'tester6'; Character = 'Bulwark'; NeedsCommit = 'a8938cba'
    Seconds = 40
    Patience = 40
    Casts = $false
    Helpers = @{}
    Watch = @{ stance = $true; previous = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'login'; cond = 'wait'; wait = 8; seconds = 12 } }
    )
    NotProven = 'A stance after a restart of the server'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Bulwark' -or $before.F.active -ne 'Defensive Stance') { 'the last logout was not in Defensive Stance: run 6.39 first' }
    }
    Judge = {
        # Not the first moment: the stance bar fills just after the login.
        $now = Last @(Lines 'stance')
        Check 'Defensive Stance is back after the login' $(if ($now) { $now.F.form -eq 2 -and $now.F.active -eq 'Defensive Stance' }) $(if ($now) { $now.Text })
    }
}
