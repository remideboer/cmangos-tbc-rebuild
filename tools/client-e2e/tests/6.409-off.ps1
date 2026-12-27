# 6.409 Second of three logins: with the tips on the client shows one, and then they are switched off. Right after 6.409-on.
@{
    Account = 'tester8'; Character = 'Firstbow'; NeedsCommit = '07295f05'
    Seconds = 90
    Patience = 40
    Casts = $false
    WorldLog = 'saveTutorials'
    Helpers = @{ F2 = '/run ClearTutorials()' }
    Watch = @{ tutorials = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('W:300', 'S:300'); Every = 2000; Observe = @{ name = 'tip'; cond = 'tutorial'; seconds = 31; setup = 'no tip came: run 6.409-on first' } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'off'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'That they stay off: 6.409 sees that'
    Judge = {
        if (!(Step 'off')) { return }
        $new = if ($Packets -match 'server log new=(\d+)') { [int] $Matches[1] }
        Check 'The server saved without an error' $(if ($null -ne $new) { $new -eq 0 }) "$new lines with saveTutorials in world.log"
    }
}
