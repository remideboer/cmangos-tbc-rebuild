# 6.64 Chain Lightning jumps to two more enemies; each jump does 70% of the one before.
$enemy = 'Theramore Combat Dummy'
$bolt = @{ cond = 'cast'; spell = 'Chain Lightning'; seconds = 20; setup = 'Chain Lightning was not cast' }
@{
    Account = 'tester7'; Character = 'Chainbolt'; NeedsCommit = 'aec49411'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 150
    Patience = 5 # the dummies stay in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; units = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # Three times: a critical hit says nothing about the 70%. It waits for 6 seconds.
        @{ Keys = @('1'); Every = 1200; Observe = $bolt + @{ name = 'one' } }
        @{ Keys = @(); Observe = @{ name = 'counted'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        @{ Keys = @('1'); Every = 1200; Observe = $bolt + @{ name = 'two' } }
        @{ Keys = @(); Observe = @{ name = 'counted two'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        @{ Keys = @('1'); Every = 1200; Observe = $bolt + @{ name = 'three' } }
        @{ Keys = @(); Observe = @{ name = 'counted three'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'The lightning between the dummies', 'Chain Heal, which works the same way for friends'
    Judge = {
        $casts = @(Lines 'cast' 'succeeded;spell=Chain Lightning')
        $counts = @(); $ratios = @()
        foreach ($cast in $casts) {
            if ($finished.At -lt $cast.At + 1) { continue }
            $hits = @(Lines 'log' 'spell=Chain Lightning;by=Chainbolt' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' -and $_.At -ge $cast.At - 0.3 -and $_.At -le $cast.At + 1.4 })
            $counts += @($hits | ForEach-Object { $_.F.unit } | Select-Object -Unique).Count
            for ($i = 1; $i -lt $hits.Count; $i++) {
                $a = $hits[$i - 1]; $b = $hits[$i]
                if ($a.Text -like 'SPELL_DAMAGE*' -and $b.Text -like 'SPELL_DAMAGE*' -and !$a.F.crit -and !$b.F.crit) { $ratios += $b.F.amount / $a.F.amount }
            }
        }
        Check 'Every cast strikes three dummies' $(if ($counts.Count) { !@($counts | Where-Object { $_ -ne 3 }).Count }) ($counts -join ', ')
        # The damage of each jump is rolled again, which moves the 70% a little.
        Check 'A jump does about 70% of the one before' $(if ($ratios.Count) { !@($ratios | Where-Object { $_ -lt 0.58 -or $_ -gt 0.82 }).Count }) (($ratios | ForEach-Object { '{0:0}%' -f ($_ * 100) }) -join ', ')
    }
}
