# 6.456 A new character knows every flight path of its faction, and flies to one that it never saw. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester31'; Character = 'Fledgling'; NeedsCommit = 'e1ab3526'
    Seconds = 780
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Dungar Longdrink' @{ F2 = '/run ClientE2E_Fly("Light''s Hope Chapel")' }
    Watch = @{ money = $true; control = $true; inside = $true }
    Steps = @(
        TalkTo 'Dungar Longdrink' 'taxi'
        LookFor 'map' 3
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'off'; cond = 'control'; on = $false; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'flight'; cond = 'control'; on = $true; seconds = 660 } }
        LookFor 'look' 3
    )
    NotProven = , $ClickNotTested
    Judge = {
        $map = Step 'map'; $off = Step 'off'; $flight = Step 'flight'; $look = Step 'look'
        if (!$map) { return }
        $rows = @(Rows 'taxi' $map.To)
        $own = 'Stormwind', 'Ironforge', 'Sentinel Hill', 'Lakeshire', 'Darkshire', 'Menethil Harbor', 'Thelsamar', 'Southshore', 'Refuge Pointe', 'Aerie Peak', 'Nethergarde Keep', 'Chillwind Camp', 'Thorium Point', "Morgan's Vigil", 'Booty Bay', "Light's Hope Chapel"
        $other = 'Undercity', 'The Sepulcher', 'Tarren Mill', 'Hammerfall', 'Revantusk Village', 'Kargath', 'Flame Crest', 'Stonard', "Grom'gol", 'Silvermoon City', 'Tranquillien'
        $places = @($rows | ForEach-Object { ($_.name -split ',')[0] })
        $missing = @($own | Where-Object { $_ -notin $places }); $wrong = @($places | Where-Object { $_ -in $other -or !$_ -or $_ -match 'Transport|Quest|Generic|INVALID|Unknown' })
        Check 'All 16 flight paths of the Alliance are on the map' (!$missing.Count) $(if ($missing.Count) { "missing: $($missing -join ', ')" } else { "$($places.Count) points" })
        Check 'No point of the Horde and none without a name' (!$wrong.Count) ($wrong -join ', ')
        if (!$off) { return }
        Check 'The character takes off' $off.Met (WhyNot "Light's Hope Chapel")
        if (!$look) { return }
        $row = First @($rows | Where-Object { $_.name -like "Light's Hope Chapel*" })
        Check 'It lands in the Eastern Plaguelands' ($flight.Met -and (Held 'inside' $look.To).F.zone -eq 'Eastern Plaguelands') "$((Held 'inside' $look.To).F.zone)"
        Check 'The price is the one of the map' ($row -and (Paid $map.To $look.To) -eq $row.cost) "$(Paid $map.To $look.To) copper, the map said $($row.cost)"
    }
}
