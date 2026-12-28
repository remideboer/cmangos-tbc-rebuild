# 4.8 A Hero learns Battle Shout rank 2 for 24 XP and no copper. After 4.7.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester2'; Character = 'Herotrain'; NeedsCommit = 'e1ab3526'; Setting = 'Hero.TrainerXp.Enable'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Ilsa Corbin' @{ F2 = '/run ClientE2E_Choose("I require warrior training.")'; F3 = '/run ClientE2E_Learn("Battle Shout", "Rank 2")' }
    Watch = @{ xp = $true; money = $true }
    Steps = @(
        TalkTo 'Ilsa Corbin' 'trainer' '' 'F2'
        @{ Keys = @(); Observe = @{ name = 'offer'; cond = 'entry'; window = 'trainer'; entry = 'Battle Shout'; rank = 'Rank 2'; kind = 'available'; seconds = 6; setup = 'Battle Shout rank 2 cannot be learned: run 4.7 first, and this test only once' } }
        PressOnce 'F3' 'learn' 4
    )
    NotProven = $ClickNotTested, 'That it is still so after a new login (4.8-relog)'
    Judge = {
        $learn = Step 'learn'
        if (!$learn) { return }
        $row = Row 'trainer' $learn.To 'Battle Shout' 'Rank 2'; $spent = XpSpent $learn.From $learn.To
        Check 'The Train button works' (Pressed 'Battle Shout') (WhyNot 'Battle Shout')
        Check 'The window says that it is learned' ($row -and $row.kind -eq 'used') "$($row.kind)"
        Check 'It costs 24 XP' ($spent -eq 24) "$spent XP"
        Check 'It costs no copper' ((Paid $learn.From $learn.To) -eq 0) "$(Paid $learn.From $learn.To)"
    }
}
