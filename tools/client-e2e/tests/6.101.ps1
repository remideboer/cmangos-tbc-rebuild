# 6.101 Shoot goes on by itself every 1.7 seconds, until another spell or a step.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Wandshot'; NeedsCommit = '17b30f47'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; cast = $true; repeats = 1; position = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # A second press would stop it.
        @{ Keys = @('1'); Every = 9000; Observe = @{ name = 'shoot'; cond = 'log'; kind = '_'; spell = 'spell=Shoot'; by = 'by=Wandshot'; seconds = 25; setup = 'the wand did not shoot' } }
        @{ Keys = @(); Observe = @{ name = 'goes on'; cond = 'wait'; wait = 9; seconds = 11 } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'fire'; cond = 'cast'; spell = 'Fire Blast'; seconds = 15; setup = 'Fire Blast was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'quiet'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('1'); Every = 9000; Observe = @{ name = 'again'; cond = 'log'; kind = '_'; spell = 'spell=Shoot'; by = 'by=Wandshot'; seconds = 25; setup = 'the wand did not shoot again' } }
        @{ Keys = @('S:500'); Every = 60000; Observe = @{ name = 'step'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'The bolt in the air', 'The first shot half a second after the key'
    Judge = {
        $shots = @(Lines 'log' 'spell=Shoot;by=Wandshot' | Where-Object { $_.Text -match '^(RANGE|SPELL)_(DAMAGE|MISSED)' })
        $fire = First (Lines 'cast' 'succeeded;spell=Fire Blast')
        $row = @($shots | Where-Object { !$fire -or $_.At -lt $fire.At + 0.6 })
        $gaps = @(for ($i = 1; $i -lt $row.Count; $i++) { $row[$i].At - $row[$i - 1].At })
        $waited = First (Lines 'met' 'goes on')
        Check 'A shot every 1.7 seconds' $(if ($gaps.Count -ge 3) { !@($gaps | Where-Object { $_ -lt 1.4 -or $_ -gt 2.1 }).Count } elseif ($waited) { $false }) ((@($gaps | ForEach-Object { '{0:0.0}' -f $_ })) -join ', ')
        $amounts = @($shots | Where-Object { $_.Text -match '_DAMAGE' -and $_.F.crit -eq 0 } | ForEach-Object { $_.F.amount })
        Check 'A shot does 140 to 259' $(if ($amounts.Count) { !@($amounts | Where-Object { $_ -lt 136 -or $_ -gt 264 }).Count }) ($amounts -join ', ')
        # A bolt that was already in the air may still land.
        $stops = { param([string] $why, $from, $until)
            if (!$from) { Check "It stops after $why" $null 'not seen'; return }
            $late = @($shots | Where-Object { $_.At -gt $from + 1 -and $_.At -lt $until })
            $lit = Last @(Lines 'repeats' | Where-Object At -le ($from + 1.2))
            Check "It stops after $why" $(if ($late.Count) { $false } elseif ($until - $from -ge 3) { $true }) "$($late.Count) shots later"
            Check "The button goes out after $why" $(if ($lit) { $lit.F.on -eq 0 }) "on=$($lit.F.on)" }
        $again = First (Lines 'step' 'again')
        & $stops 'Fire Blast' $fire.At $(if ($again) { $again.At } else { $finished.At })
        $step = First @(Lines 'step' | Where-Object Text -eq 'step')
        $walked = First @(Lines 'position' | Where-Object { $step -and $_.At -gt $step.At })
        & $stops 'a step' $walked.At $finished.At
    }
}
