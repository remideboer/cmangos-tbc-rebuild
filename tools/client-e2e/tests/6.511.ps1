# 6.511 In the trade window a companion with full bags says so too, and an item from an extra bag can be given without the bag.
# At a practice dummy, where nobody strikes. The add-on CompanionPartyBar must be the one that gives a dropped item.
# After a start of the world: 6.510, then 6.511 or 6.509. Both give food away, and 6.509 needs the whole stack.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$trade = { param($place) "/run SendAddonMessage('CompanionBar','Trade;$place','WHISPER',UnitName('player'))" }
@{
    Account = 'tester38'; Character = 'Almsgiver'; NeedsCommit = '32fd8bab'
    Patience = 30
    Casts = $false
    Goods = $true
    Seconds = 130
    Helpers = @{ F2 = '/say .companion summon Packmule'; F3 = (& $trade 1); F4 = '/run ClientE2E_Give(8952, "trade")'; F5 = '/run ClientE2E_Press("CompanionPartyBarTradeAccept")'
        F6 = '/equip Runecloth Bag'; F7 = '/run ClientE2E_Give(8952, "pack", 5)'; F8 = '/say .companion summon Haversack'; F9 = (& $trade 2); F10 = '/run ClientE2E_Give(8952, "trade", 0)' }
    Watch = @{ items = @{ used = 8952; made = 14046 }; cursor = $true; chat = $true; talk = $true; offered = @(8952, 14046) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'here' 5
        PressOnce 'F3' 'open' 3
        @{ Keys = @('F4'); Every = 900; Observe = @{ name = 'offer'; cond = 'wait'; wait = 4; seconds = 7 } }
        PressOnce 'F5' 'refused' 4
        PressOnce 'F6' 'bag' 3
        @{ Keys = @('F7'); Every = 900; Observe = @{ name = 'packed'; cond = 'wait'; wait = 4; seconds = 7 } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'other'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'Haversack was not summoned' } }
        LookFor 'there' 5
        PressOnce 'F9' 'again' 3
        @{ Keys = @('F10'); Every = 900; Observe = @{ name = 'second'; cond = 'wait'; wait = 4; seconds = 7 } }
        PressOnce 'F5' 'given' 4
    )
    NotProven = 'Dragging with the mouse; the script calls what the window calls'
    Problem = {
        $gone = First @(Lines 'pressed' @('done=0') | Where-Object { $_.F.what -match '^(give|pack) |^CompanionPartyBar' })
        if ($gone) { "$($gone.F.what): $($gone.F.why); is the new add-on CompanionPartyBar there?" }
    }
    Judge = {
        $refused = Step 'refused'
        if (!$refused) { return }
        $said = @(Lines 'talk' @('kind=party', 'from=Packmule', 'No room in my bags for that.') | Where-Object { $_.At -ge $refused.From -and $_.At -le $refused.To + 0.5 })
        Check 'Packmule says that there is no room' ([bool] $said.Count) "$($said.Count) times"
        $kept = Held 'items' $refused.To; $first = First (Lines 'items')
        Check 'and I keep the food' ($kept.F.used -eq $first.F.used) "$($first.F.used) -> $($kept.F.used)"
        $second = Step 'second'; $given = Step 'given'
        if (!$given) { return }
        $shown = Last @(Lines 'offered' | Where-Object { $_.At -ge $second.From -and $_.At -le $second.To + 0.3 })
        Check 'From the extra bag: the food is in the window and not the bag' $(if ($shown) { $shown.F.name -eq 'Roasted Quail' }) "$($shown.Text)"
        $end = Held 'items' $given.To
        $steps = @($definition.Steps | ForEach-Object { $_.Observe.name })
        $goods = { param($name) $told = @([regex]::Matches($Packets, "(?m)^goods step=$($steps.IndexOf($name)) at=\d+ who=[^\r\n]*?Haversack/(\d+)")); if ($told.Count) { [int] $told[-1].Groups[1].Value } }
        $a = & $goods 'second'; $b = & $goods 'given'
        Check 'Haversack has the five pieces' ([int] $kept.F.used - [int] $end.F.used -eq 5 -and ($null -eq $a -or $null -eq $b -or $b -eq $a + 1)) "$($kept.F.used) -> $($end.F.used); $a -> $b stacks"
        Check 'I still wear the bag' ($end.F.made -eq 1) "$($end.F.made) bag"
    }
}
