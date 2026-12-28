# 6.465 The riddle of Shav Cutiss: a wrong answer, the right one, and 5 silver. After 6.464, once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester26'; Character = 'Haircut'; NeedsCommit = 'e1ab3526'; Setting = 'Scripts.Enable'
    Seconds = 170
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Shav Cutiss' @{ F2 = '/run ClientE2E_Choose("The Barber''s Riddle")'; F3 = '/run ClientE2E_Quest()'; F4 = '/run ClientE2E_Choose("A saw.")'
        F5 = '/run ClientE2E_Choose("About your riddle...")'; F6 = '/run ClientE2E_Choose("A comb.")' }
    Watch = @{ said = 'Shav Cutiss'; money = $true }
    Steps = @(
        TalkTo 'Shav Cutiss' 'gossip'
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'quest'; cond = 'window'; window = 'detail'; seconds = 10; setup = 'the quest is not on offer: it was done already, and only a new start of the world gives it back' } }
        @{ Keys = @('F3'); Every = 3000; Observe = @{ name = 'riddle'; cond = 'window'; window = 'gossip'; text = 'What has many teeth, and never bites?'; seconds = 10 } }
        @{ Keys = @('F4'); Every = 3000; Observe = @{ name = 'wrong'; cond = 'window'; window = 'gossip'; text = 'No, no. That one bites.'; seconds = 10 } }
        @{ Keys = @('F12'); Every = 3000; Observe = @{ name = 'again'; cond = 'entry'; window = 'gossip'; entry = 'About your riddle...'; seconds = 15 } }
        @{ Keys = @('F5'); Every = 3000; Observe = @{ name = 'riddle2'; cond = 'window'; window = 'gossip'; text = 'What has many teeth, and never bites?'; seconds = 10 } }
        PressOnce 'F6' 'right' 4
        TalkTo 'Shav Cutiss' 'gossip' 2
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'reward'; cond = 'window'; window = 'reward'; seconds = 10 } }
        PressOnce 'F3' 'paid' 4
    )
    NotProven = $ClickNotTested, 'The marks above his head', 'A file that goes away and .reload scripts'
    Judge = {
        $riddle = Step 'riddle'; $wrong = Step 'wrong'; $again = Step 'again'; $right = Step 'right'; $reward = Step 'reward'; $paid = Step 'paid'
        if (!$riddle) { return }
        Check 'After Accept he asks his riddle at once' $riddle.Met "$(TextOf 'gossip' $riddle.To)"
        if ($wrong) { Check 'A saw is wrong' $wrong.Met "$(TextOf 'gossip' $wrong.To)" }
        if ($again) { Check 'After a wrong answer the quest is still open' $again.Met (@(Rows 'gossip' $again.To).name -join ', ') }
        if ($right) {
            $words = @(Lines 'said' 'by=Shav Cutiss;' | Where-Object At -ge $right.From | ForEach-Object { $_.F.text })
            Check 'A comb is right' ($words -contains 'A comb! You have a head on those shoulders, Haircut.') ($words -join ', ')
        }
        if ($reward) { $text = "$(TextOf 'reward' $reward.To)"; Check 'The quest can be handed in, with his thanks' ($reward.Met -and $text.Contains('A comb. So simple, and so few who find it. Here, you earned this.')) $text }
        if ($paid) { Check 'It pays 5 silver' ((Paid $paid.From $paid.To) -eq -500) "$(-(Paid $paid.From $paid.To)) copper" }
    }
}
