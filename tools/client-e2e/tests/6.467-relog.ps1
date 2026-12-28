# 6.467 After a new login Mining is still at 60 of 150. Only right after 6.467.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester29'; Character = 'Pitworker'; NeedsCommit = 'e1ab3526'
    Seconds = 40
    Patience = 40
    Casts = $false
    Helpers = @{}
    Watch = @{ skill = 'Mining'; previous = $true }
    Steps = @(
        LookFor 'look' 8
    )
    NotProven = 'Herbalism and Leatherworking at their own trainers', 'The same after a restart of the server'
    Problem = { NotLearnedBefore 'Pitworker' 'Journeyman Miner' '6.467' }
    Judge = {
        $look = Step 'look'
        if (!$look) { return }
        $skill = Held 'skill' $look.To
        Check 'Mining is still at 60 of 150' ($skill -and $skill.F.rank -eq 60 -and $skill.F.max -eq 150) "$($skill.Text)"
    }
}
