# Who follows the player, as the world has it. A test with Chase lets the runner ask twice a second (inspect_player); the answers go
# behind the packets. The name of an enemy says little in a cave full of them, so every one is known by its guid.

# One answer as a line: the step, the clock of the world, the player, and everybody who is after it (place, yards from the floor).
function ChaseLine([int] $step, $place) {
    $c = [cultureinfo]::InvariantCulture
    $who = foreach ($one in @($place.attackers | Where-Object { $_ })) {
        '{0}={1}/{2}/{3}/{4}' -f $one.guid, $one.name, ([double] $one.x).ToString('0.0', $c), ([double] $one.y).ToString('0.0', $c), $(if ($null -ne $one.off) { ([double] $one.off).ToString('0.0', $c) })
    }
    'chase step={0} at={1} me={2}/{3} who={4}' -f $step, $place.now, ([double] $place.x).ToString('0.0', $c), ([double] $place.y).ToString('0.0', $c), ($who -join ',')
}

# How many yards higher everybody stands who is after the player.
function AboveLine([int] $step, $place) {
    $c = [cultureinfo]::InvariantCulture
    'above step={0} at={1} who={2}' -f $step, $place.now, (@($place.attackers | Where-Object { $_ } | ForEach-Object { '{0}/{1}' -f $_.name, ([double] $_.z - [double] $place.z).ToString('0.0', $c) }) -join ',')
}

# Where the player and the companions stand.
function SpotsLine([int] $step, $place) {
    $c = [cultureinfo]::InvariantCulture
    $me = [pscustomobject]@{ name = 'me'; x = $place.x; y = $place.y }
    'spots step={0} at={1} who={2}' -f $step, $place.now, (@(@($me) + @($place.companions) | Where-Object { $_ -and $null -ne $_.x } | ForEach-Object {
        '{0}/{1}/{2}' -f $_.name, ([double] $_.x).ToString('0.0', $c), ([double] $_.y).ToString('0.0', $c) }) -join ',')
}

# How many stacks and worn items each companion has.
function GoodsLine([int] $step, $place) {
    'goods step={0} at={1} who={2}' -f $step, $place.now, (@($place.companions | Where-Object { $_ } | ForEach-Object { "$($_.name)/$($_.items)" }) -join ',')
}

# The companions beside a fight: health, mana and yards from the player. A lost fight tells by it whether the healers were empty or away.
function PartyLine([int] $step, $place) {
    $c = [cultureinfo]::InvariantCulture
    $who = foreach ($one in @($place.companions | Where-Object { $_ -and $null -ne $_.x })) {
        $away = [math]::Sqrt([math]::Pow($one.x - $place.x, 2) + [math]::Pow($one.y - $place.y, 2))
        '{0}={1}/{2}/{3}' -f $one.name, $one.health, $one.mana, $away.ToString('0.0', $c)
    }
    if ($who) { 'party step={0} at={1} who={2}' -f $step, $place.now, ($who -join ',') }
}

# How those who were after the player at the end of step $from came along to the end of step $to. For each: the least yards between it
# and the player during $to, the longest time in seconds that it stood still at more than 6 yards, and the most yards from the floor.
function Followed([string] $packets, [object[]] $steps, [string] $from, [string] $to) {
    $c = [cultureinfo]::InvariantCulture
    $names = @($steps | ForEach-Object { $_.Observe.name }); $first = $names.IndexOf($from); $last = $names.IndexOf($to)
    if ($first -lt 0 -or $last -le $first) { throw "no steps $from and $to" }
    $looks = @(foreach ($found in [regex]::Matches($packets, '(?m)^chase step=(\d+) at=(\d+) me=([-\d.]+)/([-\d.]+) who=([^\r\n]*)')) {
        $x = [double]::Parse($found.Groups[3].Value, $c); $y = [double]::Parse($found.Groups[4].Value, $c)
        $who = @{}
        foreach ($one in $found.Groups[5].Value -split ',' | Where-Object { $_ }) {
            $guid, $rest = $one -split '=', 2; $part = $rest -split '/'
            $ex = [double]::Parse($part[1], $c); $ey = [double]::Parse($part[2], $c)
            $who[$guid] = [pscustomobject]@{ Name = $part[0]; X = $ex; Y = $ey; Away = [math]::Sqrt(($ex - $x) * ($ex - $x) + ($ey - $y) * ($ey - $y)); Off = $(if ($part[3]) { [double]::Parse($part[3], $c) }) }
        }
        [pscustomobject]@{ Step = [int] $found.Groups[1].Value; At = [long] $found.Groups[2].Value; Who = $who }
    })
    $begin = @($looks | Where-Object Step -eq $first)
    # Attacked before the runner looked for the first time, or after its last look: then the first look with somebody on the way counts.
    if (!$begin.Count -or !$begin[-1].Who.Count) { $begin = @($looks | Where-Object { $_.Step -eq $first + 1 -and $_.Who.Count } | Select-Object -First 1) }
    if (!$begin.Count) { return }
    foreach ($guid in $begin[-1].Who.Keys) {
        $least = $null; $still = 0.0; $off = 0.0; $spot = $null; $since = 0
        foreach ($look in $looks | Where-Object { $_.Step -gt $first -and $_.Step -le $last }) {
            $one = $look.Who[$guid]
            if (!$one) { $spot = $null; continue }
            if ($look.Step -eq $last -and ($null -eq $least -or $one.Away -lt $least)) { $least = $one.Away }
            if ($null -ne $one.Off -and [math]::Abs($one.Off) -gt [math]::Abs($off)) { $off = $one.Off }
            if ($one.Away -le 6 -or !$spot -or [math]::Abs($spot.X - $one.X) + [math]::Abs($spot.Y - $one.Y) -gt 0.5) { $spot = $one; $since = $look.At }
            $still = [math]::Max($still, ($look.At - $since) / 1000)
        }
        [pscustomobject]@{ Name = $begin[-1].Who[$guid].Name; Least = $least; Still = $still; Off = $off }
    }
}
