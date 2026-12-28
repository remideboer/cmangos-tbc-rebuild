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

# Where everybody stood at one moment of the clock of the world, in yards: the player, the companions and the own pet as "pet".
function PaceLine([int] $step, $place) {
    $c = [cultureinfo]::InvariantCulture
    $spot = { param($name, $one) '{0}={1}/{2}' -f $name, ([double] $one.x).ToString('0.00', $c), ([double] $one.y).ToString('0.00', $c) }
    $who = @(& $spot 'me' $place) + @($place.companions | Where-Object { $_ -and $null -ne $_.x } | ForEach-Object { & $spot $_.name $_ })
    if ($place.pet -and $null -ne $place.pet.x) { $who += & $spot 'pet' $place.pet }
    'pace step={0} at={1} who={2}' -f $step, $place.now, ($who -join ',')
}

# How evenly somebody follows while the player runs in one direction during a step, by the clock of the world.
# Pieces: how many bits of the way were looked at; Odd: the part of them at less than half the speed of
# the player or at more than 1.4 times that; Still: the longest time on one spot, in seconds. $null when the player hardly moved or nobody of that name was there.
function Evenly([string] $packets, [object[]] $steps, [string] $name, [string] $who) {
    $c = [cultureinfo]::InvariantCulture
    $index = -1
    for ($i = 0; $i -lt $steps.Count; $i++) { if ($steps[$i].Observe.name -eq $name) { $index = $i } }
    if ($index -lt 0) { throw "no step $name" }
    $looks = @(foreach ($found in [regex]::Matches($packets, "(?m)^pace step=$index at=(\d+) who=(\S+)")) {
        $spots = @{}
        foreach ($one in $found.Groups[2].Value -split ',') { $part = $one -split '[=/]'; $spots[$part[0]] = @([double]::Parse($part[1], $c), [double]::Parse($part[2], $c)) }
        [pscustomobject]@{ At = [long] $found.Groups[1].Value; Me = $spots['me']; Who = $spots[$who] }
    })
    $far = { param($a, $b) [math]::Sqrt([math]::Pow($a[0] - $b[0], 2) + [math]::Pow($a[1] - $b[1], 2)) }
    # The world knows a player by the heartbeats of the client, twice a second: only from the first to the last of them.
    $moved = @(for ($i = 1; $i -lt $looks.Count; $i++) { if ((& $far $looks[$i].Me $looks[$i - 1].Me) -gt 0.05) { $i } })
    if ($moved.Count -lt 4) { return $null }
    $from = $looks[$moved[0]]; $to = $looks[$moved[-1]]
    $speed = (& $far $from.Me $to.Me) * 1000 / ($to.At - $from.At)
    # A second and a half to get going.
    $looks = @($looks | Where-Object { $_.Who -and $_.At -ge $from.At + 1500 -and $_.At -le $to.At })
    if ($looks.Count -lt 2) { return $null }
    $pieces = 0; $odd = 0; $still = 0.0; $since = $last = $looks[0]
    foreach ($look in $looks) {
        if ((& $far $look.Who $since.Who) -gt 0.3) { $since = $look }
        $still = [math]::Max($still, ($look.At - $since.At) / 1000)
        # A tick of the world is a twentieth of a second: in 0.14 seconds an even walker can seem to walk for 0.09 to 0.19.
        if ($look.At - $last.At -lt 140) { continue }
        $pace = (& $far $look.Who $last.Who) * 1000 / ($look.At - $last.At)
        $pieces++; if ($pace -lt $speed / 2 -or $pace -gt $speed * 1.4) { $odd++ }
        $last = $look
    }
    [pscustomobject]@{ Speed = $speed; Pieces = $pieces; Odd = $odd / [math]::Max(1, $pieces); Still = $still }
}
