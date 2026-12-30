# 6.409 Third of three logins: the tips for new players stay off (D-67). Right after 6.409-off, whose record says that there were tips before.
# With a new start of the world between the two it also proves that the database has it: the world makes the characters new, but not what belongs to the login.
@{
    Account = 'tester8'; Character = 'Firstbow'; NeedsCommit = '07295f05'
    Seconds = 90
    Patience = 40
    Casts = $false
    WorldLog = 'saveTutorials'
    Helpers = @{}
    Watch = @{ tutorials = $true; previous = $true }
    # The same steps as in 6.409-off, where they brought a tip, for as long as that one waits for it.
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('W:300', 'S:300'); Every = 2000; Observe = @{ name = 'look'; cond = 'wait'; wait = 31; seconds = 34 } }
    )
    NotProven = 'The same after a restart of the server, unless there was one after 6.409-off'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Firstbow' -or "$($before.F.tutorials)" -in '', 'nil', '0') { 'the last login showed no tip: run 6.409-off first' }
    }
    Judge = {
        $last = Last @(Lines 'tutorials')
        $long = Step 'look'
        Check 'No tip comes any more' $(if ($last -and [int] $last.F.count) { $false } elseif ($last -and $long -and $long.Met) { $true }) "$($last.F.count) tips"
        $new = if ($Packets -match 'server log new=(\d+)') { [int] $Matches[1] }
        Check 'The server saved without an error' $(if ($null -ne $new) { $new -eq 0 }) "$new lines with saveTutorials in world.log"
    }
}
