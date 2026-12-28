# 6.467 An apprentice becomes a journeyman: Mining goes from 60 of 75 to 60 of 150. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester29'; Character = 'Pitworker'; NeedsCommit = 'e1ab3526'
    Seconds = 80
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Gelman Stonehand' @{ F2 = '/run ClientE2E_Learn("Journeyman Miner")' }
    Watch = @{ skill = 'Mining' }
    Steps = @(
        TalkTo 'Gelman Stonehand' 'trainer'
        LookFor 'list' 3
        PressOnce 'F2' 'learn' 5
    )
    NotProven = $ClickNotTested, 'Herbalism and Leatherworking at their own trainers', 'That it is still so after a new login (6.467-relog)'
    Problem = { $list = Step 'list'; if ($list) { $skill = Held 'skill' $list.To; if (!$skill -or $skill.F.rank -ne 60 -or $skill.F.max -ne 75) { "Mining does not begin at 60 of 75: $($skill.Text)" } } }
    Judge = {
        $learn = Step 'learn'
        if (!$learn) { return }
        $skill = Held 'skill' $learn.To; $row = Row 'trainer' $learn.To 'Journeyman Miner'
        Check 'Mining is at 60 of 150' ($skill.F.rank -eq 60 -and $skill.F.max -eq 150) "$($skill.Text), $(WhyNot 'Journeyman Miner')"
        Check 'Journeyman Miner is grey in the window' ($row -and $row.kind -eq 'used') "$($row.kind)"
    }
}
