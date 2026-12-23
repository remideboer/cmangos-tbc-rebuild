# Compares one record of the observer with the expectation of a test definition. No game or window needed.
param(
    [string] $Test = '2.1',
    [Parameter(Mandatory)] [string] $Record,
    [Parameter(Mandatory)] [string] $RunId,
    [int] $UsableBelow = 20, # test 2.1; another value proves that the evaluation can fail
    [string] $Packets = '',
    [string] $Setup = '' # reason from the runner why the test could not be done
)
$ErrorActionPreference = 'Stop'
$definition = & (Join-Path $PSScriptRoot "tests\$Test.ps1")
$text = Get-Content -LiteralPath $Record -Raw
$checks = New-Object System.Collections.ArrayList
# $ok: true, false, or null when the record cannot tell.
function Check([string] $name, $ok, [string] $seen) {
    $result = if ($null -eq $ok) { 'inconclusive' } elseif ($ok) { 'pass' } else { 'fail' }
    [void] $checks.Add([pscustomobject]@{ Check = $name; Result = $result; Seen = $seen })
}
# Lines of one kind that contain all texts, oldest first.
function Lines([string] $kind, [string[]] $with = @()) {
    @($lines | Where-Object { $line = $_; $line.Kind -eq $kind -and !@($with | Where-Object { !$line.Text.Contains($_) }).Count })
}
function First([object[]] $found) { if ($found.Count) { $found[0] } }
function Last([object[]] $found) { if ($found.Count) { $found[-1] } }

# The aura or stance buttons above the action bar: the stock client has ten, and one more gives a Lua error.
function CheckForms {
    $forms = Last (Lines 'forms')
    $names = @(if ($forms) { $forms.F.names -split '/' })
    $twice = @($names | Group-Object | Where-Object Count -gt 1 | ForEach-Object { "$($_.Count) x $($_.Name)" })
    Check 'Every aura is only once on the bar' $(if ($forms) { !$twice.Count }) ($twice -join ', ')
    Check 'At most 10 auras' $(if ($forms) { $forms.F.count -le 10 }) "$($forms.F.count)"
}

$lines = @()
if ($text -notmatch [regex]::Escape("`"$RunId`"")) {
    Check 'Record belongs to this run' $false 'other run id'
} else {
    $lines = @([regex]::Matches($text, '"(-?[\d.]+)\|([\w-]+)\|([^"]*)"') | ForEach-Object {
        $f = @{}
        foreach ($m in [regex]::Matches($_.Groups[3].Value, '(\w+)=([^;]*)')) {
            $value = $m.Groups[2].Value
            $f[$m.Groups[1].Value] = if ($value -match '^-?\d{1,9}$') { [int] $value } else { $value }
        }
        [pscustomobject]@{ At = [double]::Parse($_.Groups[1].Value, [cultureinfo]::InvariantCulture)
            Kind = $_.Groups[2].Value; Text = $_.Groups[3].Value; F = $f }
    })
    $finished = First (Lines 'done')
    $timeouts = @(Lines 'timeout' | ForEach-Object Text)
    # First whether the test could be done at all; that is no verdict about the ability.
    $said = First (Lines 'setup')
    if (!$Setup -and $said) { $Setup = $said.Text }
    if (!$Setup -and $definition.Problem) { $Setup = [string] (. $definition.Problem) }
    . $definition.Judge
    if ($Packets) { Check 'Server received the cast' ($Packets -match 'CMSG_CAST_SPELL') 'recent_packets' }
}
$verdict = if ($Setup) { 'INCONCLUSIVE' } elseif ($checks.Result -contains 'fail') { 'FAIL' } elseif ($checks.Result -contains 'inconclusive') { 'INCONCLUSIVE' } else { 'PASS' }
[pscustomobject]@{ Verdict = $verdict; Setup = $Setup; Checks = $checks; NotProven = $definition.NotProven
    LuaErrors = @($lines | Where-Object Kind -eq 'lua' | ForEach-Object Text) }
