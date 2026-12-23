# Compares one record of the observer with the expectation of test 2.1 (Execute). No game or window needed.
param(
    [Parameter(Mandatory)] [string] $Record,
    [Parameter(Mandatory)] [string] $RunId,
    [int] $UsableBelow = 20,
    [int] $Cost = 15,
    [string] $Packets = '',
    [string] $Setup = '' # reason from the runner why the test could not be done
)
$ErrorActionPreference = 'Stop'
$REFUSED = "can't do that yet" # the only refusal that belongs to the health limit
$FULL = 90 # percent: the dummy starts at least this healthy
$LAG = 0.4 # seconds the button may trail behind the health bar

$text = Get-Content -LiteralPath $Record -Raw
$checks = New-Object System.Collections.ArrayList
function Check([string] $name, $ok, [string] $seen) {
    $result = if ($null -eq $ok) { 'inconclusive' } elseif ($ok) { 'pass' } else { 'fail' }
    [void] $checks.Add([pscustomobject]@{ Check = $name; Result = $result; Seen = $seen })
}

if ($text -notmatch [regex]::Escape("`"$RunId`"")) {
    Check 'Record belongs to this run' $false 'other run id'
} else {
    $lines = @([regex]::Matches($text, '"(-?[\d.]+)\|(\w+)\|([^"]*)"') | ForEach-Object {
        $f = @{}
        foreach ($m in [regex]::Matches($_.Groups[3].Value, '(\w+)=(-?\d+)')) { $f[$m.Groups[1].Value] = [int] $m.Groups[2].Value }
        [pscustomobject]@{ At = [double]::Parse($_.Groups[1].Value, [cultureinfo]::InvariantCulture)
            Kind = $_.Groups[2].Value; Text = $_.Groups[3].Value; F = $f }
    })
    $finished = @($lines | Where-Object Kind -eq 'done')[0]
    $states = @($lines | Where-Object { $_.Kind -eq 'state' -and (!$finished -or $_.At -le $finished.At) })
    $hits = @($lines | Where-Object Kind -eq 'hit')
    # First whether the test could be done at all; that is no verdict about Execute.
    if (!$Setup) {
        $said = @($lines | Where-Object Kind -eq 'setup')
        if ($said.Count) { $Setup = $said[0].Text }
        elseif (!$states.Count) { $Setup = 'no target' }
        elseif ($states[0].F.health -lt $FULL) { $Setup = "dummy started at $($states[0].F.health)% health" }
        elseif (!$hits.Count -and !@($states | Where-Object { $_.F.health -lt $states[0].F.health }).Count) { $Setup = 'dummy took no damage (out of range?)' }
        else {
            $lowest = 100
            foreach ($s in $states) {
                if ($s.F.health -ge $FULL -and $lowest -lt $FULL - 20) { $Setup = "dummy back at full health during the fight, at $($s.At) s"; break }
                $lowest = [math]::Min($lowest, $s.F.health)
            }
        }
    }
    $end = ($lines | Select-Object -Last 1).At
    $wrongAbove = 0; $wrongBelow = 0; $above = 0; $below = 0; $firstBelow = $null
    for ($i = 0; $i -lt $states.Count; $i++) {
        $s = $states[$i]
        if ($s.F.health -lt $UsableBelow -and $null -eq $firstBelow) { $firstBelow = $s.At }
        if ($s.F.rage -lt $Cost) { continue }
        $until = if ($i + 1 -lt $states.Count) { $states[$i + 1].At } else { $end }
        $long = ($until - $s.At) -gt $LAG
        if ($s.F.health -gt $UsableBelow) { $above++; if ($s.F.lit -eq 1 -and $long) { $wrongAbove++ } }
        if ($s.F.health -lt $UsableBelow) { $below++; if ($s.F.lit -eq 0 -and $long) { $wrongBelow++ } }
    }
    $limit = if ($null -eq $firstBelow) { [double]::MaxValue } else { $firstBelow }
    $refused = @($lines | Where-Object { $_.At -lt $limit -and $_.Text.Contains($REFUSED) -and
        ($_.Kind -eq 'error' -or $_.Text -like 'SPELL_CAST_FAILED*') })
    $early = @($hits | Where-Object { $_.F.health -gt $UsableBelow + 2 })
    $rageLeft = @($hits | Where-Object { $_.F.after -ne 0 })

    Check "Button dark above $UsableBelow% with enough rage" $(if ($above) { $wrongAbove -eq 0 }) "$above states, $wrongAbove lit"
    Check "Execute refused above $UsableBelow%" $(if ($early.Count) { $false } elseif ($refused.Count) { $true }) "$($refused.Count) refusals, $($early.Count) hits"
    Check "Button lit below $UsableBelow% with enough rage" $(if ($below) { $wrongBelow -eq 0 }) "$below states, $wrongBelow dark"
    Check 'Execute does damage' $(if ($below -or $hits.Count) { $hits.Count -gt 0 }) "$($hits.Count) hits"
    Check 'Rage is 0 after Execute' $(if ($hits.Count) { $rageLeft.Count -eq 0 }) (($hits | ForEach-Object { "$($_.F.rage)->$($_.F.after)" }) -join ', ')
    $byRage = @($hits | Sort-Object { $_.F.rage })
    $scale = $null
    if ($byRage.Count -ge 2 -and ($byRage[-1].F.rage - $byRage[0].F.rage) -ge 5) { $scale = $byRage[-1].F.damage -gt $byRage[0].F.damage }
    Check 'More rage gives more damage' $scale (($byRage | ForEach-Object { "$($_.F.rage) rage: $($_.F.damage)" }) -join ', ')
    if ($Packets) { Check 'Server received the cast' ($Packets -match 'CMSG_CAST_SPELL') 'recent_packets' }
}
$verdict = if ($Setup) { 'INCONCLUSIVE' } elseif ($checks.Result -contains 'fail') { 'FAIL' } elseif ($checks.Result -contains 'inconclusive') { 'INCONCLUSIVE' } else { 'PASS' }
[pscustomobject]@{ Verdict = $verdict; Setup = $Setup; Checks = $checks }
