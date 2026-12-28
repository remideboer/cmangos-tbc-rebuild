# 6.459 An orc takes off in Area 52 itself and flies to Shattrath. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester31'; Character = 'Goblinfare'; NeedsCommit = 'e1ab3526'
    Seconds = 480
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Krexcil' @{ F2 = '/run ClientE2E_Fly("Shattrath")' }
    Watch = @{ money = $true; control = $true; inside = $true }
    Steps = @(
        TalkTo 'Krexcil' 'taxi'
        LookFor 'map' 3
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'off'; cond = 'control'; on = $false; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'flight'; cond = 'control'; on = $true; seconds = 360 } }
        LookFor 'look' 3
    )
    NotProven = , $ClickNotTested
    Judge = {
        $map = Step 'map'; $off = Step 'off'; $flight = Step 'flight'; $look = Step 'look'
        if (!$map) { return }
        $here = @(Rows 'taxi' $map.To | Where-Object kind -eq 'current' | ForEach-Object name); $row = Row 'taxi' $map.To 'Shattrath, Terokkar Forest'
        Check 'The character stands at Area 52 on the map' ($here.Count -eq 1 -and $here[0] -eq 'Area 52, Netherstorm') ($here -join ', ')
        Check 'Shattrath can be reached' ($row -and $row.kind -eq 'reachable') "$($row.kind)"
        if (!$off) { return }
        Check 'The character takes off' $off.Met (WhyNot 'Shattrath')
        if (!$look) { return }
        Check 'It lands in Shattrath' ($flight.Met -and (Held 'inside' $look.To).F.zone -eq 'Shattrath City') "$((Held 'inside' $look.To).F.zone)"
        Check 'The price is the one of the map' ($row -and (Paid $map.To $look.To) -eq $row.cost) "$(Paid $map.To $look.To) copper, the map said $($row.cost)"
    }
}
