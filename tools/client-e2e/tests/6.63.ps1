# 6.63 Whirlwind strikes four enemies and Cleave two.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Whirler'; NeedsCommit = 'aec49411'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 230
    Patience = 5 # the dummies stay in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; units = $true; cast = $true; own = $true; rage = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'stance'; cond = 'stance'; form = 3; seconds = 30; setup = 'no Berserker Stance' } }
        # Button 4, Cleave, has the range of a blow.
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 4; seconds = 30; clear = 'F9'; setup = 'no dummy in melee range' } }
        # The colour of button 3 tells that there is enough rage.
        @{ Keys = @('F7', '5'); Every = 1700; Observe = @{ name = 'rage'; cond = 'lit'; button = 3; seconds = 60; setup = 'not enough rage for Whirlwind' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'whirl'; cond = 'cast'; spell = 'Whirlwind'; seconds = 15; setup = 'Whirlwind was not used' } }
        @{ Keys = @(); Observe = @{ name = 'counted'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        @{ Keys = @('F7'); Every = 1700; Observe = @{ name = 'rage again'; cond = 'lit'; button = 4; seconds = 60; setup = 'not enough rage for Cleave' } }
        # It comes with the next blow of the hammer; a second press may take it back.
        @{ Keys = @('4'); Every = 6000; Observe = @{ name = 'cleave'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Cleave'; by = 'by=Whirler'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'counted too'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The movement of the hammer', 'That a second enemy too far away is spared'
    Judge = {
        $whirl = First (Lines 'cast' 'succeeded;spell=Whirlwind')
        if (!$whirl) { return }
        $lines4 = @(Lines 'log' 'spell=Whirlwind;by=Whirler' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' -and $_.At -le $whirl.At + 1.5 })
        $n = @($lines4 | ForEach-Object { $_.F.unit } | Select-Object -Unique).Count
        Check 'Whirlwind strikes four dummies' ($n -eq 4) "$n"
        $own = @(Lines 'own'); $had = Last @($own | Where-Object At -lt ($whirl.At - 0.2)); $least = (@($own | Where-Object { $_.At -ge $whirl.At - 0.2 -and $_.At -le $whirl.At + 1.5 } | ForEach-Object { $_.F.health }) | Measure-Object -Minimum).Minimum
        Check 'It costs no health of its own' $(if ($had) { $null -eq $least -or $least -ge $had.F.health }) $(if ($had) { "$($had.F.health) -> $(if ($null -eq $least) { $had.F.health } else { $least })" })
        $first = First (Lines 'log' 'SPELL_', 'spell=Cleave;by=Whirler')
        $two = @(Lines 'log' 'SPELL_', 'spell=Cleave;by=Whirler' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' -and $_.At -le $first.At + 0.8 } | ForEach-Object { $_.F.unit } | Select-Object -Unique).Count
        Check 'Cleave strikes two' $(if ($first) { $two -eq 2 } elseif ($timeouts -contains 'cleave') { $false }) "$two"
    }
}
