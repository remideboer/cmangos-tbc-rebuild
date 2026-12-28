# 4.7 A Hero buys the tier for levels 10 to 19 with 100 XP, after a question. After 4.6, once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester2'; Character = 'Herotrain'; NeedsCommit = 'e1ab3526'; Setting = 'Hero.TrainerXp.Enable'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Ilsa Corbin' @{ F2 = '/run ClientE2E_Choose("Open training for levels 10-19")'; F3 = '/run ClientE2E_Press("StaticPopup1Button1")' }
    Watch = @{ xp = $true; money = $true }
    Steps = @(
        TalkTo 'Ilsa Corbin' 'gossip'
        @{ Keys = @(); Observe = @{ name = 'offer'; cond = 'entry'; window = 'gossip'; entry = 'Open training for levels 10-19 (100 XP)'; seconds = 6; setup = 'the tier is not for sale: it was bought already, and only a new start of the world takes it away' } }
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'question'; cond = 'window'; window = 'popup'; seconds = 10 } }
        PressOnce 'F3' 'buy' 4
    )
    NotProven = , $ClickNotTested
    Judge = {
        $question = Step 'question'; $buy = Step 'buy'
        if (!$question) { return }
        Check 'The client asks before it is paid' ($question.Met -and "$(TextOf 'popup' $question.To)" -eq 'Open training for levels 10-19 (100 XP)?') "$(TextOf 'popup' $question.To)"
        if (!$buy) { return }
        $rows = @(Rows 'trainer' $buy.To); $spent = XpSpent $question.From $buy.To
        Check 'It costs 100 XP' ($spent -eq 100) "$spent XP"
        Check 'It costs no copper' ((Paid $question.From $buy.To) -eq 0) "$(Paid $question.From $buy.To)"
        Check 'The list opens, with spells of level 10 to 18' (@($rows | Where-Object { $_.level -ge 10 -and $_.level -le 18 }).Count -ge 5) "$(@($rows | Where-Object level -ge 10).Count) of $($rows.Count)"
        Check 'No spell of level 20 or higher' (!@($rows | Where-Object level -ge 20).Count) "$($rows.Count) spells"
    }
}
