# 6.181 The auction house shows only Linen Cloth under Trade Goods, and a second click on the price turns the order around.
# After 6.178-preparation and before 6.178, which buys the baubles.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$sort = '/run AuctionFrame_OnClickSortColumn("list", "bid")'
@{
    Account = 'tester13'; Character = 'Bidder'; NeedsCommit = '7ea6af81'
    Seconds = 100
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Auctioneer Chilton' @{ F2 = '/run ClientE2E_Search("", "Trade Goods")'; F3 = '/run ClientE2E_Search("")'; F4 = $sort }
    Watch = @{ money = $true }
    Steps = @(
        TalkTo 'Auctioneer Chilton' 'auction'
        @{ Keys = @('F3'); Every = 4000; Observe = @{ name = 'all'; cond = 'entry'; window = 'auction'; entry = 'Shiny Bauble'; kind = 'list'; seconds = 15; setup = 'no Shiny Bauble in the auction house: run 6.178-preparation first' } }
        LookFor 'all of it' 4
        PressOnce 'F2' 'goods' 6
        PressOnce 'F3' 'again' 6
        PressOnce 'F4' 'sorted' 6
        PressOnce 'F4' 'turned' 6
    )
    NotProven = $ClickNotTested, 'A click on the head of the column; the script calls the function of that click', 'The other columns and the other kinds'
    Problem = {
        $all = Step 'all of it'
        if ($all) {
            $names = @(Rows 'auction' $all.To | Where-Object kind -eq 'list' | ForEach-Object name)
            if (@('Linen Cloth', 'Moss Agate', 'Shiny Bauble' | Where-Object { $_ -notin $names }).Count) { "not all three items are there: $($names -join ', ')" }
        }
    }
    Judge = {
        $goods = Step 'goods'; $sorted = Step 'sorted'; $turned = Step 'turned'
        # In the order of the window.
        $names = { param($at) @(Rows 'auction' $at | Where-Object kind -eq 'list' | Sort-Object { [int] $_.place } | ForEach-Object name) }
        if (!$goods) { return }
        $found = & $names $goods.To
        Check 'Trade Goods has only Linen Cloth' ($found.Count -and !@($found | Where-Object { $_ -ne 'Linen Cloth' }).Count) ($found -join ', ')
        if (!$sorted -or !$turned) { return }
        $first = & $names $sorted.To; $second = & $names $turned.To
        $up = 'Linen Cloth, Shiny Bauble, Moss Agate'; $down = 'Moss Agate, Shiny Bauble, Linen Cloth'
        # Other auctions may stand between them.
        $three = { param($list) @($list | Where-Object { $_ -in 'Linen Cloth', 'Moss Agate', 'Shiny Bauble' } | Select-Object -Unique) -join ', ' }
        Check 'One click sorts by price' ((& $three $first) -in $up, $down) ($first -join ', ')
        Check 'The next one turns the order around' ((& $three $second) -in $up, $down -and (& $three $second) -ne (& $three $first)) ($second -join ', ')
    }
}
