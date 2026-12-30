# How often the world broke off a tick, by the lines of world.log. Enemies stand still meanwhile and spells come late (D-27).
# What the saves of characters did to the world: slow ticks that were for more than half such a save, and saves that were lost.
# 'measured' counts all slow ticks and the line of TickMetrics at the start: without one the world does not measure, and none of them says anything.
function SaveFaults([string[]] $log) {
    $slow = $measured = 0
    foreach ($line in $log) {
        if ($line -match 'Build: [0-9a-f]{7,40}\b') { $measured = 0 } elseif ($line -match 'tick metrics on') { $measured++ }
        if ($line -notmatch 'slow tick ([\d.]+) ms') { continue }
        $measured++; $total = [double]::Parse($Matches[1], [cultureinfo]::InvariantCulture)
        if ($line -match 'save\.flush\.one ([\d.]+)' -and [double]::Parse($Matches[1], [cultureinfo]::InvariantCulture) -gt $total / 2) { $slow++ }
    }
    [pscustomobject]@{ Slow = $slow; Lost = @($log | Where-Object { $_ -match 'save of characters .* lost' }).Count; Measured = $measured }
}
# The world writes this line at its start when TickMetrics is on.
function TicksMeasured([string[]] $log) {
    $on = $false
    foreach ($line in $log) { if ($line -match 'Build: [0-9a-f]{7,40}\b') { $on = $false } elseif ($line -match 'tick metrics on') { $on = $true } }
    $on
}
function TickErrors([string[]] $log) { @($log | Where-Object { $_ -match 'ERROR \S*World - tick' }).Count }
