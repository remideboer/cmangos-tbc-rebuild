# 6.172 Travel Form is 40% faster, and after it the druid has its own speed and a mana bar again. It logs out as a cat, for 6.173.
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '676370af'
    Place = @{ map = 1; x = -3689.1; y = -4506.1; radius = 9; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 90
    Patience = 30
    Helpers = @{ F2 = '/cast Travel Form'; F3 = '/cast Cat Form'; F5 = '/cancelform' }
    Watch = @{ powerType = $true; auras = $true; position = $true; cast = $true }
    Steps = @(
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'no form'; cond = 'power'; kind = 0; seconds = 30; setup = 'the druid stays in a form' } }
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        # Aside and back, so that it goes on looking at the dummies.
        @{ Keys = @('Q:1200'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F2'); Every = 2500; Observe = @{ name = 'travel'; cond = 'buff'; who = 'player'; spell = 'Travel Form'; seconds = 12; setup = 'no Travel Form' } }
        @{ Keys = @('E:900'); Every = 60000; Observe = @{ name = 'run'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'self'; cond = 'faded'; who = 'player'; spell = 'Travel Form'; seconds = 10 } }
        @{ Keys = @('Q:1200'); Every = 60000; Observe = @{ name = 'walk again'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'cat'; cond = 'power'; kind = 3; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'The look of the cheetah and the tauren; see the pictures'
    Judge = {
        $wide = 5250; $high = 3500 # yards, WorldMapArea.dbc Dustwallow
        $speed = @{}
        foreach ($name in 'walk', 'run', 'walk again') { $step = Step $name; $speed[$name] = if ($step) { PeakSpeed ($step.From - 0.2) ($step.To + 0.2) $wide $high } }
        $told = '{0:0.0}, {1:0.0} and {2:0.0} yards a second' -f $speed['walk'], $speed['run'], $speed['walk again']
        # A bonus counts from running, 7 yards a second. On foot the character goes 7 or calmly 4.75.
        Check 'The cheetah is 40% faster than running' $(if ($speed['walk'] -gt 4 -and $speed['run'] -gt 4) { $speed['run'] / 7 -ge 1.28 -and $speed['run'] / 7 -le 1.52 }) $told
        Check 'After it the own speed' $(if ($speed['walk'] -gt 4 -and $speed['walk again'] -gt 4) { [math]::Abs($speed['walk again'] / $speed['walk'] - 1) -le 0.1 }) $told
        $self = Step 'self'; $power = if ($self) { Held 'powertype' $self.To }
        Check 'and a mana bar' $(if ($self -and $self.Met) { $power.F.kind -eq 0 } elseif ($self) { $false }) "kind $($power.F.kind)"
    }
}
