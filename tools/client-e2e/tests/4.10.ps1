# 4.10 A Hero of level 70 pays 10 gold for the tier and the copper of the list for a spell. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester2'; Character = 'Herocap'; NeedsCommit = 'e1ab3526'; Setting = 'Hero.TrainerXp.Enable'
    Seconds = 100
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Ilsa Corbin' @{ F2 = '/run ClientE2E_Choose("Open training for levels 10-19")'; F3 = '/run ClientE2E_Press("StaticPopup1Button1")'
        F4 = '/run ClientE2E_Learn("Battle Shout", "Rank 2")' }
    Watch = @{ money = $true }
    Steps = @(
        TalkTo 'Ilsa Corbin' 'gossip'
        @{ Keys = @(); Observe = @{ name = 'offer'; cond = 'entry'; window = 'gossip'; entry = 'Open training for levels 10-19'; seconds = 6; setup = 'the tier is not for sale: it was bought already, and only a new start of the world takes it away' } }
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'question'; cond = 'window'; window = 'popup'; seconds = 10; setup = 'the client did not ask whether to buy the tier' } }
        PressOnce 'F3' 'buy' 4
        PressOnce 'F4' 'learn' 4
    )
    NotProven = , $ClickNotTested
    Judge = {
        $buy = Step 'buy'; $learn = Step 'learn'
        if (!$buy -or !$learn) { return }
        $offer = Row 'trainer' $buy.To 'Battle Shout' 'Rank 2'; $row = Row 'trainer' $learn.To 'Battle Shout' 'Rank 2'
        Check 'The tier costs 10 gold' ((Paid $buy.From $buy.To) -eq 100000) "$(Paid $buy.From $buy.To) copper"
        Check 'The list opens with Battle Shout rank 2, for copper' ($offer -and $offer.kind -eq 'available' -and $offer.cost -gt 0) "$($offer.kind), $($offer.cost) copper"
        Check 'The spell costs what the list says' $(if ($offer) { (Paid $learn.From $learn.To) -eq $offer.cost }) "$(Paid $learn.From $learn.To) copper"
        Check 'The spell is learned' ($row -and $row.kind -eq 'used') "$($row.kind), $(WhyNot 'Battle Shout')"
    }
}
