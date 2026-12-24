# 6.14 What an enemy does once per fight it does again in the next fight: the enemy of 6.7 runs away again after its respawn.
# At least 5 minutes after 6.7, with no other test of tester3 in between: the client keeps one record per login.
$first = & (Join-Path $PSScriptRoot '6.7.ps1')
# 6.7 leaves the character somewhere near the spawn, with its back to it.
$first.Loading = 12
$first.Seconds = 330
$first.Watch.plates = $true
$first.Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy 'Razormane Water Seeker' -Full 90) + @($first.Steps | Select-Object -Skip 1)
$first.NotProven = @($first.NotProven) + 'A second fight with an enemy that did not die'
$first.Problem = {
    $before = First (Lines 'previous')
    $other = OtherAttacker 'Razormane Water Seeker'
    $low = First (Lines 'met' 'low')
    $away = First @(Lines 'near' 'ten=0' | Where-Object { $low -and $_.At -ge $low.At - 0.5 })
    $dead = First (Lines 'enemy' 'dead=1')
    if (!$before -or $before.F.character -ne 'Runaway' -or $before.F.killed -ne 'Razormane Water Seeker') { 'the first fight is unknown: run 6.7 first' }
    elseif ($other) { $other } elseif ($dead -and (!$away -or $dead.At -lt $away.At)) { 'the Water Seeker died before it could run' }
}
$first
