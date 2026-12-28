# 2.10 The option to Theramore at Archmage Malin is there during the quest and gone after it is given up. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester'; Character = 'Gossip'; NeedsCommit = 'e1ab3526'
    Seconds = 120
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Archmage Malin' @{ F2 = '/run ClientE2E_Abandon("Return to Jaina")'; F3 = '/run CloseGossip()' }
    Watch = @{}
    Steps = @(
        TalkTo 'Archmage Malin' 'gossip'
        @{ Keys = @(); Observe = @{ name = 'option'; cond = 'entry'; window = 'gossip'; entry = 'Can you send me to Theramore? I have an urgent message to Lady Jaina from Highlord Bolvar.'; seconds = 6; setup = 'the option is not there at the start: only a new start of the world gives the quest back' } }
        @{ Keys = @('F3'); Every = 2000; Observe = @{ name = 'closed'; cond = 'nowindow'; window = 'gossip'; seconds = 10; setup = 'the conversation does not close' } }
        PressOnce 'F2' 'abandon'
        TalkTo 'Archmage Malin' 'gossip' 2
        LookFor 'look'
    )
    NotProven = $ClickNotTested, 'The journey to Theramore itself'
    Problem = { if ((Step 'abandon') -and !(Pressed 'Return to Jaina')) { "the quest was not given up: $(WhyNot 'Return to Jaina')" } }
    Judge = {
        $look = Step 'look'
        if (!$look) { return }
        $rows = @(Rows 'gossip' $look.To)
        # The other quest of Malin shows that the new conversation has arrived.
        Check 'The other quest of Malin is still there' ((Titles $rows) -contains "Malin's Request") ($rows.name -join ', ')
        Check 'The option to Theramore is gone' (!@($rows | Where-Object { $_.name -like '*Theramore*' }).Count) ($rows.name -join ', ')
    }
}
