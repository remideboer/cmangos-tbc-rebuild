# 6.74 Shadowstep puts the rogue behind the target with its face to it: Backstab works at once, and only does so from there.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester8'; Character = 'Shadowstep'; NeedsCommit = 'aec49411'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 110
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F5 = '/cast Backstab' }
    # Button 3, Sinister Strike, has the range of a blow.
    Watch = @{ position = $true; melee = 3; log = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'step'; cond = 'cast'; spell = 'Shadowstep'; seconds = 15; setup = 'Shadowstep was not cast' } }
        @{ Keys = @('F5'); Every = 1200; Observe = @{ name = 'stab'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Backstab'; by = 'by=Shadowstep'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The flash of the step', 'An enemy that turns around: a dummy does not'
    Judge = {
        $step = First (Lines 'cast' 'succeeded;spell=Shadowstep'); if (!$step) { return }
        $path = @(Lines 'position'); $from = Last @($path | Where-Object At -le ($step.At - 0.3)); $to = Last @($path | Where-Object At -le ($step.At + 1.2))
        $moved = if ($from -and $to) { [math]::Sqrt([math]::Pow(($to.F.x - $from.F.x) * 5250 / 1e6, 2) + [math]::Pow(($to.F.y - $from.F.y) * 3500 / 1e6, 2)) } else { 0 }
        Check 'The rogue is at the dummy at once' $(if ($path.Count) { $moved -ge 4 }) ('{0:0.0} yards' -f $moved)
        $near = Last @(Lines 'melee' | Where-Object At -le ($step.At + 1.2))
        Check 'Within reach of a blow' $(if ($near) { $near.F.near -eq 1 }) $(if ($near) { $near.Text })
        $stab = First (Lines 'log' 'SPELL_', 'spell=Backstab', 'by=Shadowstep')
        $wrong = First @(Lines 'error' | Where-Object { $_.At -ge $step.At -and $_.Text -match 'behind|in front|facing' })
        Check 'Behind it, with the face to it' $(if ($wrong) { $false } elseif ($stab) { $true }) $(if ($wrong) { $wrong.Text } elseif ($stab) { $stab.Text } else { 'Backstab was not used' })
    }
}
