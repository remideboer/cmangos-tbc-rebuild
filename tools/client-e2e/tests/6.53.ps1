# 6.53 The Fire Shield of the elemental burns the one it fights every 3 seconds, and not the elemental itself.
$enemy = 'Blazing Elemental'
@{
    Account = 'tester5'; Character = 'Hotplate'; NeedsCommit = '7bdd38d4'
    Seconds = 330
    Patience = 5 # the elemental goes on fighting: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack' }
    Watch = @{ log = $true; own = $true; plates = $true; enemy = $enemy }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Full 100) + @(
        # The character never strikes.
        @{ Keys = @('W:200', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = ''; by = "by=$enemy"; seconds = 30; setup = 'the elemental did not attack' } }
        @{ Keys = @('F8'); Every = 2000; Observe = @{ name = 'burns'; cond = 'wait'; wait = 30; seconds = 34 } }
    )
    NotProven = 'The flames around the elemental; see the pictures'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $fight = First (Lines 'log' 'SWING_', "by=$($definition.Watch.enemy)")
        if (!$fight) { return }
        $ticks = @(Lines 'log' 'spell=Fire Shield', "by=$($definition.Watch.enemy)", "to=$($definition.Character)" | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $gaps = @(for ($i = 1; $i -lt $ticks.Count; $i++) { $ticks[$i].At - $ticks[$i - 1].At })
        $wrong = @($gaps | Where-Object { $_ -lt 2.4 -or $_ -gt 3.6 })
        $seen = $finished.At - $fight.At
        Check 'Fire damage every 3 seconds' $(if ($ticks.Count -ge 4) { !$wrong.Count } elseif ($seen -ge 15) { $false }) ("$($ticks.Count) times: " + (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', '))
        $sizes = @($ticks | Where-Object { $_.F.amount -gt 0 } | ForEach-Object { $_.F.amount })
        Check 'A little each time' $(if ($sizes.Count) { ($sizes | Measure-Object -Maximum).Maximum -le 60 }) ($sizes -join ', ')
        # The shield is on the elemental from its spawn, which can be the login.
        $last = Last $ticks
        Check 'It goes on burning after 30 s' $(if ($finished.At -lt 40) { $null } else { [bool] ($last -and $last.At -ge $finished.At - 4.5) }) $(if ($last) { 'last one at {0:0.0} s, the test ended at {1:0.0} s' -f $last.At, $finished.At } else { 'none' })
        # A blow of the character itself is no fire; its health after that blow is the new start.
        $mine = @(Lines 'log' "by=$($definition.Character)", "to=$($definition.Watch.enemy)" | Where-Object { $_.Text -match '_DAMAGE' })
        $hurt = $null; $whole = 100
        foreach ($state in Lines 'enemy') {
            $struck = @($mine | Where-Object { $_.At -ge $state.At - 0.6 -and $_.At -le $state.At + 0.3 }).Count
            if ($state.F.health -lt $whole -and !$struck) { $hurt = $state; break }
            $whole = $state.F.health
        }
        Check 'The elemental loses no health' $(if ($hurt) { $false } elseif ($seen -ge 10) { $true }) $(if ($hurt) { "$($hurt.F.health)% at $($hurt.At) s" })
    }
}
