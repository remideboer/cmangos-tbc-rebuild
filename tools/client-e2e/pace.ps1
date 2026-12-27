# The scripts name a distance by the milliseconds that somebody who runs 7 yards a second needs for it. A character on foot
# out of combat can be slower (CalmPace), and then it takes longer. Backwards, turning and swimming do not change.

# How long to hold the key. $speed: runSpeed of inspect_player; empty or 0 when the world does not tell it.
function HoldFor([string] $key, [int] $ms, $speed) {
    if ($key -notmatch '^[WQE]:' -or !$speed -or $speed -ge 7) { return $ms }
    # A slowed character went less far before too; only what the pace out of combat takes counts, 4.75 against 7.
    [int] [math]::Round($ms * [math]::Min(7 / $speed, 7 / 4.75))
}
