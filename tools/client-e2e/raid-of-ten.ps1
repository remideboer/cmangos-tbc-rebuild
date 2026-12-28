# What 6.415, 6.416 and 6.417 share: Raidlead calls four companions, forms a raid, and calls the other five.
# With -Typed the raid is formed by its chat command, and otherwise by what the menu sends.
param([switch] $Typed)
$first = 'Raidtank', 'Raidheal', 'Raidmage', 'Raidlock'
$second = 'Raidrogue', 'Raidshot', 'Raiddruid', 'Raidtotem', 'Raidpal'
# What Form raid (1) and End raid (0) in the menu of the CompanionPartyBar send. Its chat command summons somebody called "raid" (run 20261228-115407).
$menu = if ($Typed) { { param($on) "/say .companion raid $(if ($on) { 'on' } else { 'off' })" } } else {
    { param($on) "/run SendAddonMessage(`"CompanionBar`",`"Raid;$on`",`"WHISPER`",UnitName(`"player`"))" } }
$call = { param($names) ($names | ForEach-Object { "/say .companion summon $_" }) -join "`n" }
@{
    First = $first; Second = $second; EndRaid = (& $menu 0)
    Helpers = @{ F2 = (& $call $first); F3 = (& $menu 1); F4 = (& $call $second) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'four'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'raid'; cond = 'chat'; text = 'Raid formed'; seconds = 15; setup = 'no raid was formed' } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'nine'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    # Who is there at the end of a step; $null when the world was not asked.
    There = { param($step) $last = Last @(Company $step); if ($last) { ,@($last.Who.Keys) } }
}
