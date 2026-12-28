# 6.445 A third profession: the Train button works, and the client asks nothing. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester31'; Character = 'Threetrades'; NeedsCommit = 'e1ab3526'
    Seconds = 80
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Lilyssia Nightbreeze' @{ F2 = '/run ClientE2E_Learn("Alchemy", "Apprentice")' }
    Watch = @{ skill = @('Alchemy', 'Blacksmithing', 'Leatherworking') }
    Steps = @(
        TalkTo 'Lilyssia Nightbreeze' 'trainer'
        LookFor 'list' 3
        PressOnce 'F2' 'learn' 5
    )
    NotProven = , $ClickNotTested
    Problem = {
        $list = Step 'list'
        if ($list -and (Row 'trainer' $list.To 'Alchemy' 'Apprentice').kind -eq 'used') { 'Alchemy was learned already: only a new start of the world takes it away' }
        elseif ($list -and @($lines | Where-Object { $_.Kind -like 'skill*' -and $_.At -le $list.To } | ForEach-Object { $_.F.name } | Select-Object -Unique).Count -ne 2) { 'the character does not begin with two professions' }
    }
    Judge = {
        $list = Step 'list'; $learn = Step 'learn'
        if (!$learn) { return }
        Check 'The Train button is not grey' (Pressed 'Alchemy') (WhyNot 'Alchemy')
        $asked = First @(Lines 'window' 'name=popup;' | Where-Object { $_.At -ge $learn.From -and $_.At -le $learn.To })
        Check 'The client does not ask for a confirmation' (!$asked) "$($asked.Text)"
        foreach ($name in 'Alchemy', 'Blacksmithing', 'Leatherworking') {
            $skill = Last @($lines | Where-Object { $_.Kind -like 'skill*' -and $_.F.name -eq $name })
            Check "$name is among the skills" ($skill -and $skill.F.rank -ge 1) "$($skill.Text)"
        }
    }
}
