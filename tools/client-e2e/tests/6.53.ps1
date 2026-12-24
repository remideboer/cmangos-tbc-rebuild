# 6.53 The Fire Shield of the elemental burns the one it fights every 3 seconds, and not the elemental itself.
$enemy = 'Blazing Elemental'
@{
    Account = 'tester5'; Character = 'Hotplate'; NeedsCommit = '2e1be07a'
    Seconds = 330
    Patience = 5 # the elemental goes on fighting: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack' }
    Watch = @{ log = $true; own = $true; plates = $true; enemy = $enemy }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Full 100) + @(
        # The character never strikes.
        @{ Keys = @('W:200', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = ''; by = "by=$enemy"; seconds = 30; setup = 'the elemental did not attack' } }
        @{ Keys = @('F8'); Every = 2000; Observe = @{ name = 'burns'; cond = 'wait'; wait = 20; seconds = 24 } }
    )
    NotProven = 'The flames around the elemental; see the pictures'
    Problem = { OtherAttacker 'Blazing Elemental' }
    Judge = {
        $fight = First (Lines 'log' 'SWING_', 'by=Blazing Elemental')
        if (!$fight) { return }
        $ticks = @(Lines 'log' 'spell=Fire Shield', 'by=Blazing Elemental', 'to=Hotplate' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $gaps = @(for ($i = 1; $i -lt $ticks.Count; $i++) { $ticks[$i].At - $ticks[$i - 1].At })
        $wrong = @($gaps | Where-Object { $_ -lt 2.4 -or $_ -gt 3.6 })
        $seen = $finished.At - $fight.At
        Check 'Fire damage every 3 seconds' $(if ($ticks.Count -ge 4) { !$wrong.Count } elseif ($seen -ge 15) { $false }) ("$($ticks.Count) times: " + (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', '))
        $sizes = @($ticks | Where-Object { $_.F.amount -gt 0 } | ForEach-Object { $_.F.amount })
        Check 'A little each time' $(if ($sizes.Count) { ($sizes | Measure-Object -Maximum).Maximum -le 60 }) ($sizes -join ', ')
        $hurt = First @(Lines 'enemy' | Where-Object { $_.F.health -lt 100 })
        Check 'The elemental loses no health' $(if ($hurt) { $false } elseif ($seen -ge 10) { $true }) $(if ($hurt) { "$($hurt.F.health)% at $($hurt.At) s" })
    }
}
