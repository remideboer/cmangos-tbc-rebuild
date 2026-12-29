# A step with Route = @(@(x, y), ...) walks past those points before its Keys are pressed. The runner asks the world where the
# character stands and which way it looks (inspect_player), so a key that was held a little too long is made good at the next point.

# The next keys on the way: $me has x, y and o of inspect_player; $index is the point that the character walks to.
function RouteMove($me, [object[]] $points, [int] $index) {
    while ($index -lt $points.Count) {
        $dx = $points[$index][0] - $me.x; $dy = $points[$index][1] - $me.y
        $far = [math]::Sqrt($dx * $dx + $dy * $dy)
        if ($far -gt 1.5) { break }
        $index++
    }
    if ($index -ge $points.Count) { return [pscustomobject]@{ Index = $index; Turn = ''; Walk = ''; Yards = 0; Far = 0 } }
    $angle = [math]::IEEERemainder([math]::Atan2($dy, $dx) - $me.o, 2 * [math]::PI)
    # The client turns half a circle a second.
    $turn = if ([math]::Abs($angle) -gt 0.08) { '{0}:{1}' -f $(if ($angle -gt 0) { 'A' } else { 'D' }), [int] ([math]::Abs($angle) / [math]::PI * 1000) } else { '' }
    $yards = [math]::Min($far, 12)
    [pscustomobject]@{ Index = $index; Turn = $turn; Walk = "W:$([int] ($yards / 7 * 1000))"; Yards = $yards; Far = $far }
}

# How often in a row the character came no nearer to its point. $try is the last answer.
function RouteTry($try, [int] $index, [double] $far) {
    if (!$try -or $try.Index -ne $index -or $far -lt $try.Near - 0.5) { return [pscustomobject]@{ Index = $index; Near = $far; Times = 0 } }
    [pscustomobject]@{ Index = $index; Near = $try.Near; Times = $try.Times + 1 }
}
# Something in the way that the map does not show: a step to the left, a longer one to the right, and so on, then 'blocked'.
function RouteAside([int] $times) {
    if ($times -lt 2) { return '' }
    if ($times -gt 6) { return 'blocked' }
    '{0}:{1}' -f $(if ($times % 2) { 'E' } else { 'Q' }), (($times - 1) * 300)
}
