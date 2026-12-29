# Other people may play while the tests run. The runner has a client folder of its own and looks only at the processes that it
# started and at the characters of its own login. Who else is in the world stands in the result, with the distance.

$SIGHT = 100 # yards at which a client shows other players
$REACH = 40 # within the range of spells, of a fight and of the enemies that follow somebody
$OPEN = 0, 1, 530 # everybody has his own copy of every other map

# Of the running clients only those of the own folder. $clients: Id and Path of every process.
function ClientsIn([object[]] $clients, [string] $folder) {
    $start = $folder.TrimEnd('\') + '\'
    @($clients | Where-Object { $_ -and $_.Path -and $_.Path.StartsWith($start, [StringComparison]::OrdinalIgnoreCase) } | ForEach-Object Id)
}
# The names in the answer of list_online that are not in $mine.
function Others([object[]] $players, [string[]] $mine) { @($players | Where-Object { $_ -and $_.name -notin $mine }) }

# Keeps for every other player the nearest distance to the character; -1 when it was never on the same map.
function Notice([hashtable] $seen, $me, $other) {
    $yards = if ($me -and $me.map -in $OPEN -and $other.map -eq $me.map -and $null -ne $other.x) { [math]::Sqrt([math]::Pow($me.x - $other.x, 2) + [math]::Pow($me.y - $other.y, 2)) } else { -1 }
    $before = if ($seen.ContainsKey($other.name)) { $seen[$other.name] } else { -1 }
    $seen[$other.name] = if ($before -lt 0) { $yards } elseif ($yards -lt 0) { $before } else { [math]::Min($before, $yards) }
}
function OthersText([hashtable] $seen) {
    @($seen.Keys | Sort-Object | ForEach-Object {
        $yards = $seen[$_]
        "$_ $(if ($yards -lt 0 -or $yards -gt $SIGHT) { 'out of sight' } else { "within sight, $([int] $yards) yards" })"
    }) -join '; '
}
# Why the run proves nothing; empty when nobody came near enough to change what is measured.
function Disturbed([hashtable] $seen) {
    $near = @($seen.Keys | Sort-Object | Where-Object { $seen[$_] -ge 0 -and $seen[$_] -le $REACH } | ForEach-Object { "$_ ($([int] $seen[$_]) yards)" })
    if ($near.Count) { "another player was near: $($near -join ', ')" }
}
# A test that changes something for everybody, like a festival, waits until nobody else is there. $texts: the macros of the test.
function ForEverybody([string[]] $texts) {
    @($texts | ForEach-Object { [regex]::Matches("$_", '(?m)\.(holiday (?:start|stop)[^\r\n]*|reload\b[^\r\n]*|xprate\b[^\r\n]*)') } | ForEach-Object { $_.Groups[1].Value.Trim() } | Select-Object -Unique)
}
