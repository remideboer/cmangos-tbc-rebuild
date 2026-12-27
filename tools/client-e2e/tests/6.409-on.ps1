# 6.409 First of three logins: the tips for new players on again, so that the second login can show one.
@{
    Account = 'tester8'; Character = 'Firstbow'; NeedsCommit = '07295f05'
    Seconds = 50
    Patience = 40
    Casts = $false
    WorldLog = 'saveTutorials'
    Helpers = @{ F2 = '/run ResetTutorials()' }
    Watch = @{ tutorials = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'reset'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'That the tips are back: 6.409-off sees that'
    Judge = {
        if (!(Step 'reset')) { return }
        $new = if ($Packets -match 'server log new=(\d+)') { [int] $Matches[1] }
        Check 'The server saved without an error' $(if ($null -ne $new) { $new -eq 0 }) "$new lines with saveTutorials in world.log"
    }
}
