# 6.178 Bidder buys the five Shiny Baubles of Haggler at once for their price. After 6.178-preparation and 6.181.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester13'; Character = 'Bidder'; NeedsCommit = '7ea6af81'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Auctioneer Chilton' @{ F2 = '/run ClientE2E_Search("Shiny Bauble")'; F3 = '/run ClientE2E_Buyout("Shiny Bauble")' }
    Watch = @{ money = $true; mail = $true }
    Steps = @(
        TalkTo 'Auctioneer Chilton' 'auction'
        @{ Keys = @('F2'); Every = 4000; Observe = @{ name = 'found'; cond = 'entry'; window = 'auction'; entry = 'Shiny Bauble'; kind = 'list'; seconds = 15; setup = 'no Shiny Bauble in the auction house: run 6.178-preparation first' } }
        LookFor 'before' 4
        PressOnce 'F3' 'after' 6
        # The window keeps the old list until the next search.
        PressOnce 'F2' 'look' 6
    )
    NotProven = $ClickNotTested, 'What is in the mailbox: that is a thing in the world, and only a click opens it', 'The message to Haggler and the money after an hour'
    Judge = {
        $before = Step 'before'; $after = Step 'after'
        if (!$after) { return }
        $row = First @(Rows 'auction' $before.To | Where-Object { $_.kind -eq 'list' -and $_.name -eq 'Shiny Bauble' })
        Check 'Five baubles are for sale at once for 1 gold' ($row -and $row.count -eq 5 -and $row.buyout -eq 10000) $(if ($row) { "$($row.count) for $($row.buyout)" } else { 'not in the list' })
        Check 'The client sends the purchase' (Pressed 'Shiny Bauble') (WhyNot 'Shiny Bauble')
        Check 'It costs 1 gold' ((Paid $before.To $after.To) -eq 10000) "$(Paid $before.To $after.To) copper"
        $look = Step 'look'
        if ($look) {
            # A lot of an earlier round may stand there too: exactly one goes.
            $was, $left = foreach ($when in $before.To, $look.To) { @(Rows 'auction' $when | Where-Object { $_.kind -eq 'list' -and $_.name -eq 'Shiny Bauble' }).Count }
            Check 'The baubles are not for sale any more' ($was -and $left -eq $was - 1) "$left in the list, before that $was"
        }
        Check 'Mail is waiting' ((Held 'mail' $after.To).F.waiting -eq 1) "$((Held 'mail' $after.To).Text)"
    }
}
