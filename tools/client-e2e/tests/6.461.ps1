# 6.461 What is meant for travelling keeps its speed with the calm pace: Aspect of the Cheetah and the donkey, 9.1 yards a second.
@{
    Account = 'tester31'; Character = 'Strider'; NeedsCommit = 'fa93dadf'
    Seconds = 110
    Patience = 30
    Helpers = @{ F5 = '/dismount' }
    Watch = @{ auras = $true; position = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('Q:1200'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 2.8; seconds = 5 } }
        @{ Keys = @('1'); Every = 3000; Observe = @{ name = 'aspect'; cond = 'buff'; who = 'player'; spell = 'Aspect of the Cheetah'; seconds = 15; setup = 'no Aspect of the Cheetah' } }
        @{ Keys = @('E:1200'); Every = 60000; Observe = @{ name = 'cheetah'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('2'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Donkey'; seconds = 25; setup = 'no donkey, see 6.430' } }
        @{ Keys = @('Q:1200'); Every = 60000; Observe = @{ name = 'donkey'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'end'; cond = 'faded'; who = 'player'; spell = 'Travel Donkey'; seconds = 10 } }
    )
    NotProven = 'Ghost Wolf, Travel Form, Sprint and Dash'
    Judge = {
        $speed = @{}
        foreach ($name in 'walk', 'cheetah', 'donkey') { $step = Step $name; if ($step) { $speed[$name] = PeakSpeed ($step.From - 0.1) ($step.To + 0.1) 3470.83 2314.58 } } # yards, WorldMapArea.dbc Elwynn
        if (!$speed['walk']) { return }
        Check 'Without anything it is the calm pace' $(if ($speed['walk'] -gt 1) { $speed['walk'] -ge 4.4 -and $speed['walk'] -le 5.2 }) ('{0:0.0} yards a second' -f $speed['walk'])
        foreach ($name in 'cheetah', 'donkey') {
            if ($speed.ContainsKey($name)) { Check "The $name has the speed of before, 9.1" $(if ($speed[$name] -gt 1) { $speed[$name] -ge 8.6 -and $speed[$name] -le 9.8 }) ('{0:0.0} yards a second' -f $speed[$name]) }
        }
    }
}
