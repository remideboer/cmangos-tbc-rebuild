# A player who walked past its enemy stands with its back to it, and then neither blows nor spells land (6.306, 27 December).
# A step back brings the enemy in front again: a practice dummy stays where it is, and another enemy follows.

# The steps back that are still to do. The server names the wrong side only once, so one message is worth three small steps.
function StepsBack([int] $left, [string[]] $packets) {
    if (@($packets | Where-Object { $_ -match 'SMSG_ATTACKSWING_BADFACING' }).Count) { 3 } else { $left }
}
# A step that steers by itself, or a test in which the player turns away on purpose (Facing = $false), is left alone.
function MayTurn($definition, $step) {
    $definition.Facing -ne $false -and $step -and !$step.Toward -and !@($step.Keys | Where-Object { $_ -match '^[ADQE](:|$)' }).Count
}
# Spells that were refused because something stands between, and during which step. Since 7b4767fb the server looks at walls (D-60).
function NoSight($lines) {
    $step = 'the start'
    $during = foreach ($line in $lines) {
        if ($line.Kind -eq 'step') { $step = $line.Text } elseif ($line.Kind -eq 'error' -and $line.Text -match 'line of sight') { $step }
    }
    (@($during) | Where-Object { $_ } | Group-Object | ForEach-Object { "$($_.Count) x in '$($_.Name)'" }) -join ', '
}
# How often the player heard that it faced the wrong way, and how often after the last of its own blows and spells that arrived.
function WrongWay($lines, [string] $character) {
    $wrong = @($lines | Where-Object { $_.Kind -eq 'error' -and $_.Text -match 'facing the wrong way|needs to be in front of you' })
    $own = @($lines | Where-Object { $_.Kind -eq 'log' -and $_.Text -match '^(SWING|SPELL|RANGE)_(DAMAGE|MISSED);' -and $_.F.by -eq $character })
    $last = if ($own.Count) { $own[-1].At } else { 0 }
    [pscustomobject]@{ All = $wrong.Count; Since = @($wrong | Where-Object At -gt $last).Count }
}
