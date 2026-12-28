# 5.7 The habitat counts wolves only: a dead bear changes nothing in .habitat.
$enemy = 'Young Forest Bear'
@{
    Account = 'tester33'; Character = 'Bearslayer'; NeedsCommit = '4f24308a'
    Seconds = 150
    Patience = 20
    Casts = $false
    Helpers = @{ F2 = '/say .habitat'; F7 = "/target $enemy`n/startattack"; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; deaths = $true; plates = $true; near = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 4000; Observe = @{ name = 'all'; cond = 'chat'; text = ' alive'; seconds = 40; setup = 'no answer to .habitat' } }
    ) + @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy) + @(
        @{ Keys = @('F7', 'W:200'); Every = 900; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 40; setup = 'the bear did not die' } }
        @{ Keys = @(); Observe = @{ name = 'rest after'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'later'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'A murloc'
    Problem = { if (@(Lines 'death' 'Gray Forest Wolf').Count) { 'a wolf died too' } }
    Judge = {
        $enemy = 'Young Forest Bear'
        $counts = @(foreach ($line in Lines 'chat' ' alive') { if ($line.Text -match '(\d+) of (\d+) alive') { [pscustomobject]@{ At = $line.At; Now = [int] $Matches[1] } } })
        $dead = First (Lines 'death' $enemy)
        if (!$dead) { return }
        $before = Last @($counts | Where-Object At -lt $dead.At); $after = Last @($counts | Where-Object At -gt $dead.At)
        Check 'The bear changes nothing' $(if ($before -and $after) { $before.Now -eq $after.Now }) "$($before.Now) wolves, $($after.Now) after it"
    }
}
