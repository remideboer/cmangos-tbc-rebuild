# 6.538 What changes before a logout: gear, a button, the quest log, money, the mail, and what a companion wears.
# First of three. After it 6.538-relog and then 6.538-companion, with nothing else on this account in between. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester44'; Character = 'Hoarder'; NeedsCommit = 'b1b5e4b9'
    Seconds = 150
    Patience = 40
    Casts = $false
    Helpers = TalkKeys 'Auctioneer Chilton' @{ F2 = '/say .companion summon Satchel'; F3 = "/run SendAddonMessage('CompanionBar','Trade;1','WHISPER',UnitName('player'))"
        F4 = '/run ClientE2E_Give(2153, "trade")'; F5 = '/run ClientE2E_Press("CompanionPartyBarTradeAccept")'
        F6 = '/equip Skinning Knife'; F7 = "/run if HasAction(1) then PickupAction(1) PlaceAction(9) end`n/run ClientE2E_Abandon(`"Gold Dust Exchange`")"
        F9 = '/run ClientE2E_Offer("Moss Agate")'; F10 = '/run ClientE2E_Sell(20000, 30000)'; F8 = '/run ClientE2E_CancelAuction("Moss Agate")' }
    Watch = @{ kept = $true; quests = $true; buttons = $true; mail = $true; money = $true; hand = $true; chat = $true; items = @{ used = 2153; made = 1206 } }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'here' 5
        PressOnce 'F3' 'open' 3
        @{ Keys = @('F4'); Every = 900; Observe = @{ name = 'vest'; cond = 'wait'; wait = 4; seconds = 7 } }
        PressOnce 'F5' 'worn' 4
        PressOnce 'F6' 'knife' 2
        PressOnce 'F7' 'changed' 2
        TalkTo 'Auctioneer Chilton' 'auction'
        PressOnce 'F9' 'offer' 2
        @{ Keys = @('F10'); Every = 4000; Observe = @{ name = 'sold'; cond = 'consumed'; item = 1206; seconds = 14; setup = 'the auction did not begin' } }
        LookFor 'listed' 3
        PressOnce 'F8' 'cancel' 5
        LookFor 'end' 2
    )
    NotProven = $ClickNotTested, 'That all of it outlives a logout: that is 6.538-relog and 6.538-companion'
    Problem = {
        $load = Step 'load'
        if ($load -and ((Held 'items' $load.To).F.used -ne 1 -or (Held 'items' $load.To).F.made -ne 1)) { 'the vest or the agate is not in the bags: only a new start of the world brings them back' }
    }
    Judge = {
        $load = Step 'load'; $end = Step 'end'
        if (!$end) { return }
        Check 'The companion puts on the vest' ([bool] (Lines 'chat' 'Satchel puts on Polished Scale Vest.')) ''
        Check 'The knife is in the hand' ((Held 'hand' $end.To).F.item -eq 7005) (Held 'hand' $end.To).Text
        $was = (Held 'buttons' $load.To).F.names; $now = (Held 'buttons' $end.To).F.names
        Check 'The first button lies somewhere else' ($now -and $now -ne $was) "$was, then $now"
        $log = (Held 'quests' $end.To).F.log
        Check 'One quest is gone, the other is there' ($log -match 'Kobold Candles' -and $log -notmatch 'Gold Dust Exchange') $log
        $paid = Paid $load.To $end.To
        Check 'The deposit is paid' ($paid -gt 0) "$paid copper"
        Check 'The agate waits in the mail' ((Held 'mail' $end.To).F.waiting -eq 1) "$((Held 'mail' $end.To).Text), cancel: $(WhyNot 'cancel Moss Agate')"
    }
}
