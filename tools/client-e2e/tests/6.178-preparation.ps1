# 6.178 and 6.181, the seller: Haggler offers five Shiny Baubles, twenty Linen Cloth and a Moss Agate. Bidder looks for them and buys.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester12'; Character = 'Haggler'; NeedsCommit = '7ea6af81'
    Seconds = 130
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Auctioneer Chilton' @{
        F2 = '/run ClientE2E_Offer("Shiny Bauble")'; F3 = '/run ClientE2E_Sell(5000, 10000)'
        F4 = '/run ClientE2E_Offer("Linen Cloth")'; F5 = '/run ClientE2E_Sell(1000, 2000)'
        F6 = '/run ClientE2E_Offer("Moss Agate")'; F7 = '/run ClientE2E_Sell(20000, 30000)'
    }
    Watch = @{ bag = @(6529, 2589, 1206); money = $true }
    Steps = @(
        TalkTo 'Auctioneer Chilton' 'auction'
        LookFor 'start' 2
        PressOnce 'F2' 'baubles' 2
        @{ Keys = @('F3'); Every = 4000; Observe = @{ name = 'baubles sold'; cond = 'consumed'; item = 6529; seconds = 14 } }
        PressOnce 'F4' 'cloth' 2
        @{ Keys = @('F5'); Every = 4000; Observe = @{ name = 'cloth sold'; cond = 'consumed'; item = 2589; seconds = 14 } }
        PressOnce 'F6' 'agate' 2
        @{ Keys = @('F7'); Every = 4000; Observe = @{ name = 'agate sold'; cond = 'consumed'; item = 1206; seconds = 14 } }
        LookFor 'end' 3
    )
    NotProven = $ClickNotTested, 'Dragging the item with the mouse; the script puts it in the field with the functions of the client'
    Problem = {
        $start = Step 'start'
        if ($start -and (Held 'bag' $start.To).F.i6529 -ne 5) { "the bag holds $((Held 'bag' $start.To).Text): only a new start of the world fills it" }
    }
    Judge = {
        $start = Step 'start'; $end = Step 'end'
        foreach ($item in @('baubles sold', 'five Shiny Baubles'), @('cloth sold', 'Linen Cloth'), @('agate sold', 'Moss Agate')) {
            $sold = Step $item[0]
            if ($sold) { Check "The $($item[1]) leave the bag when the auction begins" $sold.Met $(if ($sold.Met) { '0 in the bag' } else { WhyNot 'sell' }) }
        }
        if (!$end) { return }
        $row = First @(Rows 'auction' $end.To | Where-Object { $_.kind -eq 'owner' -and $_.name -eq 'Shiny Bauble' })
        Check 'The window lists the baubles with their prices' ($row -and $row.count -eq 5 -and $row.least -eq 5000 -and $row.buyout -eq 10000) $(if ($row) { "$($row.count), from $($row.least), at once for $($row.buyout)" } else { 'not in the list' })
        Check 'There is a deposit to pay' ((Paid $start.To $end.To) -gt 0) "$(Paid $start.To $end.To) copper"
    }
}
