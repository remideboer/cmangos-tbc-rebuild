# 6.325 Gunther Weller gives five percent off to who is Friendly with Stormwind. The player stands in his shop: the way from the auction house
# was blocked by a railing in rounds 28 and 29.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester33'; Character = 'Spearman'; NeedsCommit = '7ea6af81'
    Seconds = 130
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Gunther Weller' @{ F2 = '/run ClientE2E_Choose("I want to browse")'; F3 = '/run ClientE2E_Buy("Short Spear")' }
    Watch = @{ money = $true; bag = , 15810 }
    Steps = @(
        @{ Keys = @('F11'); Every = 1500; Observe = @{ name = 'npc'; cond = 'unit'; who = 'target'; unit = 'Gunther Weller'; seconds = 60; setup = 'Gunther Weller is not there' } }
        # The client skips a conversation with a single choice.
        @{ Keys = @('F12', 'F2'); Every = 3000; Observe = @{ name = 'shop'; cond = 'entry'; window = 'merchant'; entry = 'Short Spear'; seconds = 20 } }
        LookFor 'list' 2
        PressOnce 'F3' 'buy' 5
    )
    NotProven = $ClickNotTested, 'Another reputation than Friendly'
    Judge = {
        $shop = Step 'shop'; $list = Step 'list'; $buy = Step 'buy'
        if (!$shop) { return }
        Check 'He sells the Short Spear' $shop.Met $(if ($shop.Met) { 'in the list' } else { WhyNot 'I want to browse' })
        if (!$list) { return }
        $row = Row 'merchant' $list.To 'Short Spear'
        Check 'It is for sale for 96 silver and 37 copper' ($row -and $row.price -eq 9637) "$($row.price) copper"
        if (!$buy) { return }
        Check 'That is what goes off the money' ((Paid $list.To $buy.To) -eq 9637) "$(Paid $list.To $buy.To) copper"
        Check 'The spear is in the bag' ((Held 'bag' $buy.To).F.i15810 -eq (Held 'bag' $list.To).F.i15810 + 1) "$((Held 'bag' $buy.To).Text)"
    }
}
