# 6.112 Flurry comes with a critical blow, makes the next ones faster and goes after three ordinary blows. Deep Wounds bleeds after it.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Flurried'; NeedsCommit = 'f558780f'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 190
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    # A dummy that should have died is whole again and out of the fight, so the attack is started over and over.
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; periodic = $true; auras = $true; marks = $true; combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        # Attack has no range that the client can tell. The next dummy, until a blow lands.
        @{ Keys = @('F7', 'F7', 'F9'); Every = 1300; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Flurried'; seconds = 40; setup = 'no blow on the dummy' } }
        @{ Keys = @('F7'); Every = 1300; Observe = @{ name = 'fight'; cond = 'wait'; wait = 75; seconds = 80 } }
    )
    NotProven = 'The chance on a critical blow', 'The red numbers of Deep Wounds; see the pictures'
    Problem = { OtherAttacker 'Theramore Combat Dummy' }
    Judge = {
        $swings = @(Lines 'log' 'by=Flurried' | Where-Object { $_.Text -match '^SWING_' })
        $crit = { param($s) $s.Text -like 'SWING_DAMAGE*' -and $s.F.crit -eq 1 }
        $plain = { param($s) $s.Text -like 'SWING_DAMAGE*' -and $s.F.crit -eq 0 }
        # The moments at which Flurry came and went.
        $turns = @(); $was = $false
        foreach ($state in Lines 'buffs') {
            $is = ($state.F.names -split '/') -contains 'Flurry'
            if ($is -ne $was) { $turns += [pscustomobject]@{ At = $state.At; On = $is }; $was = $is }
        }
        $on = { param($at) $t = Last @($turns | Where-Object At -le $at); $t -and $t.On }
        $came = @($turns | Where-Object On)
        $crits = @($swings | Where-Object { & $crit $_ })
        $wrong = First @($came | Where-Object { $c = $_; !@($crits | Where-Object { [math]::Abs($_.At - $c.At) -le 0.7 }).Count })
        Check 'Flurry comes with a critical blow' $(if ($wrong) { $false } elseif ($came.Count) { $true } elseif ($crits.Count) { $false }) "$($crits.Count) critical blows, $($came.Count) times Flurry"
        # The time to the next blow is set at a blow; more than 4.5 seconds is a pause of the attack.
        $fast = @(); $slow = @()
        for ($i = 1; $i -lt $swings.Count; $i++) {
            $time = $swings[$i].At - $swings[$i - 1].At
            if ($time -gt 4.5) { continue }
            $begin = & $on ($swings[$i - 1].At + 0.5); $end = & $on ($swings[$i].At - 0.2)
            if ($begin -and $end) { $fast += $time } elseif (!$begin -and !$end) { $slow += $time }
        }
        $middle = { param($of) $sorted = @($of | Sort-Object); $sorted[[math]::Floor($sorted.Count / 2)] }
        $seen = @($(if ($fast.Count) { '{0:0.0} s with it ({1} times)' -f (& $middle $fast), $fast.Count }), $(if ($slow.Count) { '{0:0.0} s without ({1} times)' -f (& $middle $slow), $slow.Count })) -ne $null
        Check 'With Flurry a blow takes 2.8 seconds instead of 3.6' $(if ($fast.Count -ge 3) { [math]::Abs((& $middle $fast) - 2.77) -le 0.25 -and (!$slow.Count -or [math]::Abs((& $middle $slow) - 3.6) -le 0.3) }) ($seen -join ', ')
        # Three ordinary blows in a row use it up. A row with a miss says nothing.
        $rows = @(); $row = 0; $clean = $false
        foreach ($swing in $swings) {
            if (& $crit $swing) { $row = 0; $clean = $true } elseif (& $plain $swing) { $row++ } else { $clean = $false }
            if ($clean -and $row -gt 0) { $rows += [pscustomobject]@{ N = $row; Left = [bool] (& $on ($swing.At + 0.5)) } }
        }
        $early = @($rows | Where-Object { $_.N -lt 3 -and !$_.Left }).Count; $late = @($rows | Where-Object { $_.N -ge 3 -and $_.Left }).Count
        $third = @($rows | Where-Object N -eq 3).Count
        Check 'Flurry is gone after three ordinary blows, not earlier' $(if (!$came.Count) { $null } elseif ($early -or $late) { $false } elseif ($third) { $true }) "$third times three in a row, $early times too early, $late times too late"
        $marked = @(Lines 'marks' | Where-Object { $_.F.names -match 'Deep Wound' }).Count
        $ticks = @(Lines 'log' 'SPELL_PERIODIC_DAMAGE', 'spell=Deep Wound', 'by=Flurried' | Where-Object { $_.F.amount -gt 0 })
        Check 'Deep Wounds is on the dummy and bleeds' $(if ($marked -and $ticks.Count -ge 2) { $true } elseif ($crits.Count) { $false }) "$($ticks.Count) times damage$(if (!$marked) { ', no debuff' })"
    }
}
