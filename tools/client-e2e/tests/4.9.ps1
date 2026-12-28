# 4.9 A Hero with too little XP hears what the tier costs, and pays nothing.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester2'; Character = 'Heropoor'; NeedsCommit = 'e1ab3526'; Setting = 'Hero.TrainerXp.Enable'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Ilsa Corbin' @{ F2 = '/run ClientE2E_Choose("Open training for levels 10-19")'; F3 = '/run ClientE2E_Press("StaticPopup1Button1")' }
    Watch = @{ xp = $true }
    Steps = @(
        TalkTo 'Ilsa Corbin' 'gossip'
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'question'; cond = 'window'; window = 'popup'; seconds = 10; setup = 'the client did not ask whether to buy the tier' } }
        PressOnce 'F3' 'buy' 4
    )
    NotProven = , $ClickNotTested
    Problem = {
        $buy = Step 'buy'
        if ($buy -and (Held 'xp' $buy.From).F.now -ge 100) { 'the character has XP enough' }
        elseif ($buy -and !(Pressed 'StaticPopup1Button1')) { "the question was not answered: $(WhyNot 'StaticPopup1Button1')" }
    }
    Judge = {
        $buy = Step 'buy'
        if (!$buy) { return }
        $xp = (Held 'xp' $buy.From).F.now; $told = Last (Lines 'chat' 'Levels 10-19 cost')
        Check 'The chat says what it costs and what there is' ($told -and $told.Text -eq "Levels 10-19 cost 100 XP; you have $xp.") "$($told.Text)"
        Check 'No XP is taken' ((XpSpent $buy.From $buy.To) -eq 0) "$(XpSpent $buy.From $buy.To) XP"
        Check 'No list of spells opens' ($null -eq (TextOf 'trainer' $buy.To)) "$(TextOf 'trainer' $buy.To)"
    }
}
