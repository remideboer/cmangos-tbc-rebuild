# A client folder beside that of the player, and what two clients at the same time need: a meeting folder in which the two runners tell each other
# how far they are. A file <role>.<word> in it means that this role got there: world, the name of a step that was met, or end.
# One client folder does not do: both would write Config.wtf, the plan of the add-on and the pictures that the runner counts.

$MARK = 'made-by-client-e2e.txt'
function IsLink([string] $path) { (Test-Path -LiteralPath $path) -and [bool] ((Get-Item -LiteralPath $path -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) }

# The second folder has files of its own, and only Data is shared. A folder that this script did not make is left alone.
function SecondClient([string] $first, [string] $second) {
    if ((Test-Path -LiteralPath $second) -and !(Test-Path -LiteralPath (Join-Path $second $MARK))) { throw "$second exists and was not made by this script." }
    [void] (New-Item -ItemType Directory -Force -Path $second)
    [IO.File]::WriteAllText((Join-Path $second $MARK), "Second client for two-clients.ps1. Data is a link to $first\Data.`r`n")
    Get-ChildItem -LiteralPath $first -File -Force | Where-Object { $_.Extension -in '.exe', '.dll', '.wtf' } | Copy-Item -Destination $second -Force
    foreach ($name in 'Screenshots', 'Errors', 'Logs', 'Cache') { [void] (New-Item -ItemType Directory -Force -Path (Join-Path $second $name)) }
    # Settings and add-ons as the player has them now. Of the last time only the records of ClientE2E stay, one per login: some tests read what
    # the login before them saw. A plan of an older run cannot be read.
    $accounts = Join-Path $second 'WTF\Account'
    $records = @(if (Test-Path -LiteralPath $accounts) {
        Get-ChildItem -LiteralPath $accounts -Directory | ForEach-Object { Join-Path $_.FullName 'SavedVariables\ClientE2E.lua' } | Where-Object { Test-Path -LiteralPath $_ } |
            ForEach-Object { @{ Path = $_; Bytes = [IO.File]::ReadAllBytes($_); Written = (Get-Item -LiteralPath $_).LastWriteTime } }
    })
    foreach ($name in 'WTF', 'Interface') {
        $own = Join-Path $second $name
        if (IsLink $own) { throw "$own is a link." }
        if (Test-Path -LiteralPath $own) { Remove-Item -LiteralPath $own -Recurse -Force }
        if (Test-Path -LiteralPath (Join-Path $first $name)) { Copy-Item -LiteralPath (Join-Path $first $name) -Destination $own -Recurse }
    }
    foreach ($record in $records) {
        [void] (New-Item -ItemType Directory -Force -Path (Split-Path $record.Path))
        [IO.File]::WriteAllBytes($record.Path, $record.Bytes)
        (Get-Item -LiteralPath $record.Path).LastWriteTime = $record.Written
    }
    $data = Join-Path $second 'Data'
    if (!(Test-Path -LiteralPath $data)) { [void] (New-Item -ItemType Junction -Path $data -Target (Join-Path $first 'Data')) }
    if (!(IsLink $data)) { throw "$data is no link." }
}
# First the link itself, never what it leads to.
function RemoveSecondClient([string] $second) {
    if (!(Test-Path -LiteralPath (Join-Path $second $MARK))) { throw "$second was not made by this script." }
    $data = Join-Path $second 'Data'
    if (Test-Path -LiteralPath $data) {
        if (!(IsLink $data)) { throw "$data is no link." }
        [IO.Directory]::Delete($data, $false)
    }
    if (@(Get-ChildItem -LiteralPath $second -Recurse -Force -Directory | Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint }).Count) { throw "$second has another link." }
    Remove-Item -LiteralPath $second -Recurse -Force
}

function Tell([string] $meet, [string] $role, [string] $word, [string] $text = '') { if ($meet) { [IO.File]::WriteAllText((Join-Path $meet "$role.$word"), $text) } }
function Told([string] $meet, [string] $role, [string] $word) { Test-Path -LiteralPath (Join-Path $meet "$role.$word") }
function PartnerOf([string] $role) { if ($role -eq 'a') { 'b' } else { 'a' } }

# A step with WaitFor presses no key before the partner got there. 'go', 'wait', or 'gone' when the partner stopped without it.
function Turn([string] $meet, [string] $role, $step) {
    if (!$meet -or !$step -or !$step.WaitFor) { return 'go' }
    $partner = PartnerOf $role
    if (Told $meet $partner $step.WaitFor) { 'go' } elseif (Told $meet $partner 'end') { 'gone' } else { 'wait' }
}
# One verdict of the two. What one of them did not get says nothing when the other could not do its part.
function PairVerdict($a, $b) {
    $both = @($a, $b)
    if (@($both | Where-Object { !$_ }).Count -or $both.Verdict -contains 'NO RECORD') { 'NO RECORD' }
    elseif (@($both | Where-Object { $_.Setup -or $_.Problem }).Count) { 'INCONCLUSIVE' }
    elseif ($both.Verdict -contains 'FAIL') { 'FAIL' }
    elseif ($both.Verdict -contains 'INCONCLUSIVE') { 'INCONCLUSIVE' }
    else { 'PASS' }
}
