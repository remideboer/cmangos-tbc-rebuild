# 6.68 Consecration burns all six dummies around the paladin every second for 8 seconds, and stops with the ground.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Hallowed'; NeedsCommit = 'aec49411'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 110
    Patience = 5 # the dummies stay in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; units = $true; periodic = $true; cast = $true; enemy = $enemy }
    # Attack and Consecration have no range that the client can tell; the place is between the dummies.
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'burn'; cond = 'cast'; spell = 'Consecration'; seconds = 20; setup = 'Consecration was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'burns'; cond = 'wait'; wait = 11; seconds = 14 } }
    )
    # The client shows no debuff: Consecration has "no aura icon" (AttributesEx 0x10000000) in its Spell.dbc.
    NotProven = 'The light on the ground; see the pictures', 'That an enemy that walks off is spared'
    Judge = {
        $cast = First (Lines 'cast' 'succeeded;spell=Consecration'); if (!$cast) { return }
        $ticks = @(Lines 'log' 'spell=Consecration;by=Hallowed' | Where-Object { $_.Text -match '^SPELL_(PERIODIC_DAMAGE|DAMAGE)' })
        $groups = @($ticks | Group-Object { $_.F.unit })
        $long = $finished.At -ge $cast.At + 10
        Check 'All six dummies burn' $(if ($long) { $groups.Count -eq 6 }) "$($groups.Count)"
        $numbers = @($groups | ForEach-Object Count | Sort-Object)
        Check 'Every second, for 8 seconds' $(if ($long) { $numbers.Count -and $numbers[0] -ge 7 -and $numbers[-1] -le 8 }) "$($numbers -join ', ') times"
        $amounts = @($ticks | ForEach-Object { $_.F.amount } | Select-Object -Unique)
        Check 'For 64' $(if ($amounts.Count) { !@($amounts | Where-Object { $_ -lt 58 -or $_ -gt 70 }).Count }) ($amounts -join ', ')
        $end = Last @($ticks | Sort-Object At)
        Check 'It stops with the ground' $(if ($long -and $end) { $end.At - $cast.At -le 9 }) $(if ($end) { 'last burn after {0:0.0} s' -f ($end.At - $cast.At) } else { 'no burn' })
    }
}
