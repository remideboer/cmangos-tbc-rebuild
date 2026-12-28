# The add-on cannot read whether a companion sits on a mount, nor how far away one of nine is. A test with Company lets the runner
# ask the world twice a second (inspect_player), and the answers go behind the packets. What the player sees is in the pictures.

# One answer as a line: the step, the player (speed, mount) and every companion (yards away, mount, fight).
function CompanyLine([int] $step, $place) {
    $c = [cultureinfo]::InvariantCulture
    $who = foreach ($one in @($place.companions | Where-Object { $_ -and $null -ne $_.x })) {
        $away = [math]::Sqrt([math]::Pow($one.x - $place.x, 2) + [math]::Pow($one.y - $place.y, 2))
        '{0}={1}/{2}/{3}' -f $one.name, $away.ToString('0.0', $c), [int] $one.mount, [int] [bool] $one.inCombat
    }
    'company step={0} speed={1} mount={2} who={3}' -f $step, ([double] $place.runSpeed).ToString('0.00', $c), [int] $place.mount, ($who -join ',')
}

# The answers during one step, oldest first; $steps are those of the test definition.
function CompanyIn([string] $packets, [object[]] $steps, [string] $name) {
    $c = [cultureinfo]::InvariantCulture
    $index = -1
    for ($i = 0; $i -lt $steps.Count; $i++) { if ($steps[$i].Observe.name -eq $name) { $index = $i } }
    if ($index -lt 0) { throw "no step $name" }
    foreach ($found in [regex]::Matches($packets, "(?m)^company step=$index speed=([\d.]+) mount=(\d+) who=(\S*)")) {
        $who = [ordered]@{}
        foreach ($one in $found.Groups[3].Value -split ',' | Where-Object { $_ }) {
            $part = $one -split '[=/]'
            $who[$part[0]] = [pscustomobject]@{ Away = [double]::Parse($part[1], $c); Mount = [int] $part[2]; Fight = $part[3] -eq '1' }
        }
        [pscustomobject]@{ Speed = [double]::Parse($found.Groups[1].Value, $c); Mount = [int] $found.Groups[2].Value; Who = $who }
    }
}
